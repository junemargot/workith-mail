#!/bin/bash

# Workith Mail - 메인 배포 스크립트
# AWS Dev 환경 자동 배포 및 관리

set -e

# 스크립트 디렉토리
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"

# 기본 설정
DEFAULT_ENVIRONMENT="dev"
DEFAULT_BRANCH="develop"
DEFAULT_COMPOSE_FILE="docker-compose.aws-dev.yml"

# 색상 코드
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# 로그 함수들
log_info() {
    echo -e "${BLUE}[INFO]${NC} $(date '+%Y-%m-%d %H:%M:%S') - $1"
}

log_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $(date '+%Y-%m-%d %H:%M:%S') - $1"
}

log_warning() {
    echo -e "${YELLOW}[WARNING]${NC} $(date '+%Y-%m-%d %H:%M:%S') - $1"
}

log_error() {
    echo -e "${RED}[ERROR]${NC} $(date '+%Y-%m-%d %H:%M:%S') - $1"
}

# 에러 처리
error_exit() {
    log_error "$1"
    exit 1
}

# 도움말 출력
show_help() {
    cat << EOF
Workith Mail 배포 스크립트

사용법:
    $0 [옵션] [명령]

옵션:
    -e, --env ENVIRONMENT      배포 환경 (dev, staging, prod) [기본값: dev]
    -b, --branch BRANCH        Git 브랜치 [기본값: develop]
    -f, --file COMPOSE_FILE    Docker Compose 파일 [기본값: docker-compose.aws-dev.yml]
    -s, --skip-build          빌드 건너뛰기
    -q, --quiet               조용한 모드 (최소한의 출력)
    -h, --help                이 도움말 표시

명령:
    deploy                    전체 배포 (기본값)
    build                     빌드만 실행
    start                     서비스 시작
    stop                      서비스 중지
    restart                   서비스 재시작
    status                    서비스 상태 확인
    logs                      로그 보기
    update                    코드 업데이트 및 재배포
    backup                    데이터 백업
    restore [백업파일]         데이터 복원
    health                    헬스체크
    cleanup                   정리 작업

예시:
    $0                        # dev 환경에 develop 브랜치 배포
    $0 -e prod -b main deploy # prod 환경에 main 브랜치 배포
    $0 status                 # 서비스 상태 확인
    $0 logs backend           # 백엔드 로그 보기
    $0 backup                 # 데이터 백업

EOF
}

# 변수 초기화
ENVIRONMENT="$DEFAULT_ENVIRONMENT"
BRANCH="$DEFAULT_BRANCH"
COMPOSE_FILE="$DEFAULT_COMPOSE_FILE"
SKIP_BUILD=false
QUIET=false
COMMAND="deploy"

# 명령행 인수 파싱
while [[ $# -gt 0 ]]; do
    case $1 in
        -e|--env)
            ENVIRONMENT="$2"
            shift 2
            ;;
        -b|--branch)
            BRANCH="$2"
            shift 2
            ;;
        -f|--file)
            COMPOSE_FILE="$2"
            shift 2
            ;;
        -s|--skip-build)
            SKIP_BUILD=true
            shift
            ;;
        -q|--quiet)
            QUIET=true
            shift
            ;;
        -h|--help)
            show_help
            exit 0
            ;;
        deploy|build|start|stop|restart|status|logs|update|backup|restore|health|cleanup)
            COMMAND="$1"
            shift
            break
            ;;
        *)
            log_error "알 수 없는 옵션: $1"
            show_help
            exit 1
            ;;
    esac
done

# 환경 검증
validate_environment() {
    case "$ENVIRONMENT" in
        dev|staging|prod)
            ;;
        *)
            error_exit "지원되지 않는 환경: $ENVIRONMENT (dev, staging, prod만 지원)"
            ;;
    esac
}

# 사전 검사
check_prerequisites() {
    log_info "사전 검사 중..."
    
    # Docker 확인
    if ! command -v docker &> /dev/null; then
        error_exit "Docker가 설치되지 않았습니다."
    fi
    
    if ! docker info &> /dev/null; then
        error_exit "Docker 데몬이 실행되지 않았습니다."
    fi
    
    # Docker Compose 확인
    if ! command -v docker-compose &> /dev/null; then
        error_exit "Docker Compose가 설치되지 않았습니다."
    fi
    
    # Git 확인
    if ! command -v git &> /dev/null; then
        error_exit "Git이 설치되지 않았습니다."
    fi
    
    # 프로젝트 디렉토리 확인
    if [ ! -f "$PROJECT_ROOT/$COMPOSE_FILE" ]; then
        error_exit "Docker Compose 파일을 찾을 수 없습니다: $PROJECT_ROOT/$COMPOSE_FILE"
    fi
    
    # 환경 변수 파일 확인
    if [ ! -f "$PROJECT_ROOT/.env" ]; then
        log_warning ".env 파일이 없습니다. .env.example을 참고하여 생성해주세요."
    fi
    
    log_success "사전 검사 완료"
}

# Git 코드 업데이트
update_code() {
    log_info "Git 코드 업데이트 중... (브랜치: $BRANCH)"
    
    cd "$PROJECT_ROOT"
    
    # 현재 변경사항 확인
    if ! git diff-index --quiet HEAD --; then
        log_warning "로컬에 커밋되지 않은 변경사항이 있습니다."
        echo "계속 진행하시겠습니까? (y/N)"
        read -r response
        if [[ ! "$response" =~ ^[Yy]$ ]]; then
            error_exit "배포가 취소되었습니다."
        fi
    fi
    
    # 브랜치 변경 및 pull
    git fetch origin
    git checkout "$BRANCH" || error_exit "브랜치 변경에 실패했습니다: $BRANCH"
    git pull origin "$BRANCH" || error_exit "코드 업데이트에 실패했습니다."
    
    log_success "코드 업데이트 완료"
}

# 환경 변수 설정
setup_environment() {
    log_info "환경 변수 설정 중... (환경: $ENVIRONMENT)"
    
    # 환경별 프로파일 설정
    export SPRING_PROFILES_ACTIVE="aws-$ENVIRONMENT"
    export ENVIRONMENT="$ENVIRONMENT"
    
    # 환경 변수 파일 로드
    if [ -f "$PROJECT_ROOT/.env" ]; then
        set -a
        source "$PROJECT_ROOT/.env"
        set +a
        log_success "환경 변수 로드 완료"
    fi
}

# Docker 이미지 빌드
build_images() {
    if [ "$SKIP_BUILD" = true ]; then
        log_info "빌드 건너뛰기 (--skip-build 옵션)"
        return
    fi
    
    log_info "Docker 이미지 빌드 중..."
    
    cd "$PROJECT_ROOT"
    
    # 백엔드 빌드
    log_info "백엔드 이미지 빌드 중..."
    docker-compose -f "$COMPOSE_FILE" build backend || error_exit "백엔드 빌드 실패"
    
    # 프론트엔드 빌드
    log_info "프론트엔드 이미지 빌드 중..."
    docker-compose -f "$COMPOSE_FILE" build frontend || error_exit "프론트엔드 빌드 실패"
    
    log_success "Docker 이미지 빌드 완료"
}

# 서비스 시작
start_services() {
    log_info "서비스 시작 중..."
    
    cd "$PROJECT_ROOT"
    
    # 서비스 시작
    docker-compose -f "$COMPOSE_FILE" up -d || error_exit "서비스 시작 실패"
    
    # 서비스 상태 확인
    sleep 10
    check_services_health
    
    log_success "서비스 시작 완료"
}

# 서비스 중지
stop_services() {
    log_info "서비스 중지 중..."
    
    cd "$PROJECT_ROOT"
    docker-compose -f "$COMPOSE_FILE" down || error_exit "서비스 중지 실패"
    
    log_success "서비스 중지 완료"
}

# 서비스 재시작
restart_services() {
    log_info "서비스 재시작 중..."
    
    stop_services
    start_services
    
    log_success "서비스 재시작 완료"
}

# 서비스 상태 확인
check_status() {
    log_info "서비스 상태 확인 중..."
    
    cd "$PROJECT_ROOT"
    docker-compose -f "$COMPOSE_FILE" ps
    
    echo ""
    log_info "컨테이너 리소스 사용량:"
    docker stats --no-stream --format "table {{.Container}}\t{{.CPUPerc}}\t{{.MemUsage}}\t{{.MemPerc}}\t{{.NetIO}}\t{{.BlockIO}}"
}

# 헬스체크
check_services_health() {
    log_info "서비스 헬스체크 중..."
    
    local max_attempts=30
    local attempt=1
    
    # 백엔드 헬스체크
    while [ $attempt -le $max_attempts ]; do
        if curl -s -f http://localhost:8082/actuator/health &> /dev/null; then
            log_success "백엔드 서비스가 정상입니다."
            break
        fi
        
        if [ $attempt -eq $max_attempts ]; then
            log_error "백엔드 서비스 헬스체크 실패"
            return 1
        fi
        
        log_info "백엔드 서비스 대기 중... ($attempt/$max_attempts)"
        sleep 5
        ((attempt++))
    done
    
    # 프론트엔드 헬스체크
    attempt=1
    while [ $attempt -le $max_attempts ]; do
        if curl -s -f http://localhost:3000/health &> /dev/null; then
            log_success "프론트엔드 서비스가 정상입니다."
            break
        fi
        
        if [ $attempt -eq $max_attempts ]; then
            log_error "프론트엔드 서비스 헬스체크 실패"
            return 1
        fi
        
        log_info "프론트엔드 서비스 대기 중... ($attempt/$max_attempts)"
        sleep 5
        ((attempt++))
    done
    
    # 데이터베이스 헬스체크
    if docker exec workith-postgres pg_isready -U mail_user -d mail_db &> /dev/null; then
        log_success "데이터베이스 서비스가 정상입니다."
    else
        log_error "데이터베이스 서비스 헬스체크 실패"
        return 1
    fi
    
    log_success "모든 서비스가 정상적으로 실행 중입니다."
    
    # 접속 정보 출력
    echo ""
    log_info "=== 서비스 접속 정보 ==="
    echo "- 메인 애플리케이션: https://dev.workith.com"
    echo "- API 문서: https://dev.workith.com/swagger-ui.html"
    echo "- MailHog: http://$(curl -s http://169.254.169.254/latest/meta-data/public-ipv4):8025"
    echo "- MinIO Console: http://$(curl -s http://169.254.169.254/latest/meta-data/public-ipv4):9001"
    echo "- Grafana: http://$(curl -s http://169.254.169.254/latest/meta-data/public-ipv4):3001"
}

# 로그 보기
show_logs() {
    local service="${1:-}"
    
    cd "$PROJECT_ROOT"
    
    if [ -n "$service" ]; then
        log_info "$service 서비스 로그:"
        docker-compose -f "$COMPOSE_FILE" logs -f --tail=100 "$service"
    else
        log_info "모든 서비스 로그:"
        docker-compose -f "$COMPOSE_FILE" logs -f --tail=50
    fi
}

# 데이터 백업
backup_data() {
    log_info "데이터 백업 중..."
    
    local backup_dir="/opt/workith-mail/backups"
    local timestamp=$(date +%Y%m%d_%H%M%S)
    local backup_file="$backup_dir/backup_$timestamp.tar.gz"
    
    mkdir -p "$backup_dir"
    
    # 데이터베이스 백업
    log_info "데이터베이스 백업 중..."
    docker exec workith-postgres pg_dump -U mail_user -d mail_db > "$backup_dir/db_$timestamp.sql"
    
    # 볼륨 데이터 백업
    log_info "볼륨 데이터 백업 중..."
    cd "$PROJECT_ROOT"
    tar -czf "$backup_file" \
        -C / \
        opt/workith-mail/data \
        "$backup_dir/db_$timestamp.sql" \
        2>/dev/null || log_warning "일부 파일 백업 실패"
    
    # 임시 SQL 파일 삭제
    rm -f "$backup_dir/db_$timestamp.sql"
    
    log_success "백업 완료: $backup_file"
    
    # 오래된 백업 정리 (7일 이상)
    find "$backup_dir" -name "backup_*.tar.gz" -mtime +7 -delete 2>/dev/null || true
}

# 데이터 복원
restore_data() {
    local backup_file="$1"
    
    if [ -z "$backup_file" ]; then
        log_error "백업 파일을 지정해주세요."
        echo "사용법: $0 restore [백업파일경로]"
        exit 1
    fi
    
    if [ ! -f "$backup_file" ]; then
        error_exit "백업 파일을 찾을 수 없습니다: $backup_file"
    fi
    
    log_warning "데이터 복원은 기존 데이터를 덮어씁니다."
    echo "계속 진행하시겠습니까? (y/N)"
    read -r response
    if [[ ! "$response" =~ ^[Yy]$ ]]; then
        log_info "복원이 취소되었습니다."
        exit 0
    fi
    
    log_info "데이터 복원 중: $backup_file"
    
    # 서비스 중지
    stop_services
    
    # 백업 파일 추출
    cd /
    tar -xzf "$backup_file" || error_exit "백업 파일 추출 실패"
    
    # 서비스 재시작
    start_services
    
    log_success "데이터 복원 완료"
}

# 정리 작업
cleanup() {
    log_info "정리 작업 실행 중..."
    
    # 사용하지 않는 Docker 이미지/컨테이너 정리
    docker system prune -f --volumes
    
    # 오래된 로그 파일 정리
    find /opt/workith-mail/logs -name "*.log*" -mtime +30 -delete 2>/dev/null || true
    
    log_success "정리 작업 완료"
}

# 전체 배포 프로세스
deploy() {
    log_info "=== Workith Mail 배포 시작 ==="
    log_info "환경: $ENVIRONMENT"
    log_info "브랜치: $BRANCH"
    log_info "Compose 파일: $COMPOSE_FILE"
    echo ""
    
    check_prerequisites
    update_code
    setup_environment
    build_images
    restart_services
    
    log_success "=== 배포 완료 ==="
    
    # 배포 후 정보 출력
    echo ""
    log_info "배포된 서비스에 대한 정보:"
    check_status
}

# 메인 실행부
main() {
    validate_environment
    
    case "$COMMAND" in
        deploy)
            deploy
            ;;
        build)
            check_prerequisites
            setup_environment
            build_images
            ;;
        start)
            check_prerequisites
            setup_environment
            start_services
            ;;
        stop)
            stop_services
            ;;
        restart)
            restart_services
            ;;
        status)
            check_status
            ;;
        logs)
            show_logs "$1"
            ;;
        update)
            check_prerequisites
            update_code
            setup_environment
            build_images
            restart_services
            ;;
        backup)
            backup_data
            ;;
        restore)
            restore_data "$1"
            ;;
        health)
            check_services_health
            ;;
        cleanup)
            cleanup
            ;;
        *)
            log_error "알 수 없는 명령: $COMMAND"
            show_help
            exit 1
            ;;
    esac
}

# 스크립트 실행
main "$@"