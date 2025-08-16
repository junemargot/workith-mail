#!/bin/bash

# Workith Mail - 프로덕션 배포 스크립트
# 안전한 운영 환경 배포를 위한 단계별 검증 및 롤백 기능

set -e

# 스크립트 디렉토리
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"

# 프로덕션 설정
ENVIRONMENT="prod"
BRANCH="main"
COMPOSE_FILE="docker-compose.aws.yml"
BACKUP_DIR="/opt/workith-mail/backups"
ROLLBACK_DIR="/opt/workith-mail/rollback"

# 색상 코드
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
PURPLE='\033[0;35m'
NC='\033[0m'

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

log_step() {
    echo -e "${PURPLE}[STEP]${NC} $(date '+%Y-%m-%d %H:%M:%S') - $1"
}

# 에러 처리
error_exit() {
    log_error "$1"
    echo ""
    log_error "프로덕션 배포가 실패했습니다. 롤백을 고려해주세요."
    echo "롤백 명령: $0 rollback"
    exit 1
}

# 배포 승인 확인
confirm_deployment() {
    echo ""
    log_warning "⚠️  프로덕션 환경 배포를 시작합니다!"
    echo ""
    echo "배포 정보:"
    echo "- 환경: $ENVIRONMENT"
    echo "- 브랜치: $BRANCH"
    echo "- 시간: $(date)"
    echo ""
    
    read -p "프로덕션 배포를 계속하시겠습니까? (YES 입력): " confirmation
    
    if [ "$confirmation" != "YES" ]; then
        log_info "배포가 취소되었습니다."
        exit 0
    fi
    
    echo ""
    log_step "5초 후 배포를 시작합니다..."
    sleep 5
}

# 사전 검증
pre_deployment_checks() {
    log_step "1. 사전 검증 실행 중..."
    
    # 현재 서비스 상태 확인
    log_info "현재 서비스 상태 확인 중..."
    cd "$PROJECT_ROOT"
    if ! docker-compose -f "$COMPOSE_FILE" ps | grep -q "Up"; then
        error_exit "현재 서비스가 실행되지 않고 있습니다."
    fi
    
    # Git 저장소 상태 확인
    log_info "Git 저장소 상태 확인 중..."
    if ! git diff-index --quiet HEAD --; then
        error_exit "커밋되지 않은 변경사항이 있습니다. 먼저 커밋해주세요."
    fi
    
    # 브랜치 확인
    current_branch=$(git branch --show-current)
    if [ "$current_branch" != "$BRANCH" ]; then
        log_info "브랜치를 $BRANCH로 변경 중..."
        git fetch origin
        git checkout "$BRANCH"
        git pull origin "$BRANCH"
    fi
    
    # 환경 변수 파일 확인
    if [ ! -f "$PROJECT_ROOT/.env" ]; then
        error_exit ".env 파일이 없습니다."
    fi
    
    # 필수 환경 변수 확인
    source "$PROJECT_ROOT/.env"
    local required_vars=("JWT_SECRET" "GOOGLE_CLIENT_ID" "GOOGLE_CLIENT_SECRET" "DB_PASSWORD" "REDIS_PASSWORD")
    for var in "${required_vars[@]}"; do
        if [ -z "${!var}" ]; then
            error_exit "필수 환경 변수가 설정되지 않았습니다: $var"
        fi
    done
    
    # 디스크 공간 확인 (최소 2GB 필요)
    available_space=$(df "$PROJECT_ROOT" | tail -1 | awk '{print $4}')
    if [ "$available_space" -lt 2097152 ]; then  # 2GB in KB
        error_exit "디스크 공간이 부족합니다. 최소 2GB가 필요합니다."
    fi
    
    log_success "사전 검증 완료"
}

# 백업 생성
create_backup() {
    log_step "2. 현재 상태 백업 생성 중..."
    
    local timestamp=$(date +%Y%m%d_%H%M%S)
    local backup_name="prod_backup_$timestamp"
    
    mkdir -p "$BACKUP_DIR"
    mkdir -p "$ROLLBACK_DIR"
    
    # 데이터베이스 백업
    log_info "데이터베이스 백업 중..."
    docker exec workith-postgres pg_dump -U mail_user -d mail_db > "$BACKUP_DIR/${backup_name}_db.sql" || error_exit "데이터베이스 백업 실패"
    
    # 현재 코드 상태 백업
    log_info "코드 상태 백업 중..."
    cd "$PROJECT_ROOT"
    git rev-parse HEAD > "$ROLLBACK_DIR/previous_commit.txt"
    
    # 환경 설정 백업
    cp .env "$ROLLBACK_DIR/.env.backup"
    
    # Docker 이미지 백업 (현재 실행 중인 이미지 태그 저장)
    log_info "현재 이미지 정보 백업 중..."
    docker images --format "{{.Repository}}:{{.Tag}}" | grep workith-mail > "$ROLLBACK_DIR/image_tags.txt" || true
    
    # 볼륨 데이터 백업
    log_info "볼륨 데이터 백업 중..."
    tar -czf "$BACKUP_DIR/${backup_name}_volumes.tar.gz" \
        -C / \
        opt/workith-mail/data \
        opt/workith-mail/ssl \
        2>/dev/null || log_warning "일부 볼륨 백업 실패"
    
    # 백업 완료 기록
    echo "$backup_name" > "$ROLLBACK_DIR/latest_backup.txt"
    
    log_success "백업 생성 완료: $backup_name"
}

# 코드 업데이트
update_code() {
    log_step "3. 코드 업데이트 중..."
    
    cd "$PROJECT_ROOT"
    
    # 최신 코드 pull
    git fetch origin
    git reset --hard origin/$BRANCH || error_exit "코드 업데이트 실패"
    
    # 변경사항 확인
    local changes=$(git log --oneline -10)
    log_info "최근 변경사항:"
    echo "$changes"
    
    log_success "코드 업데이트 완료"
}

# 의존성 및 설정 검증
validate_dependencies() {
    log_step "4. 의존성 및 설정 검증 중..."
    
    # Docker Compose 파일 검증
    cd "$PROJECT_ROOT"
    docker-compose -f "$COMPOSE_FILE" config >/dev/null || error_exit "Docker Compose 설정 오류"
    
    # Backend 의존성 확인 (Gradle)
    if [ -f "backend/gradlew" ]; then
        log_info "Backend 의존성 확인 중..."
        cd backend
        ./gradlew dependencies --quiet || error_exit "Backend 의존성 검증 실패"
        cd ..
    fi
    
    # Frontend 의존성 확인 (pnpm)
    if [ -f "frontend/package.json" ]; then
        log_info "Frontend 의존성 확인 중..."
        cd frontend
        if command -v pnpm &> /dev/null; then
            pnpm install --frozen-lockfile || error_exit "Frontend 의존성 설치 실패"
        fi
        cd ..
    fi
    
    log_success "의존성 검증 완료"
}

# 빌드 및 테스트
build_and_test() {
    log_step "5. 빌드 및 테스트 실행 중..."
    
    cd "$PROJECT_ROOT"
    
    # 프로덕션 환경 변수 설정
    export SPRING_PROFILES_ACTIVE="aws-prod"
    export ENVIRONMENT="prod"
    
    # Backend 빌드
    log_info "Backend 빌드 중..."
    docker-compose -f "$COMPOSE_FILE" build backend || error_exit "Backend 빌드 실패"
    
    # Frontend 빌드
    log_info "Frontend 빌드 중..."
    docker-compose -f "$COMPOSE_FILE" build frontend || error_exit "Frontend 빌드 실패"
    
    # 기본 헬스체크 테스트 (빌드된 이미지로)
    log_info "빌드된 이미지 기본 테스트 중..."
    
    # 임시로 새 이미지 실행하여 기본 동작 확인
    docker run --rm -d --name workith-backend-test workith-mail-backend:latest || error_exit "Backend 이미지 테스트 실패"
    sleep 10
    
    # 헬스체크 엔드포인트 확인
    if docker exec workith-backend-test curl -f http://localhost:8082/actuator/health >/dev/null 2>&1; then
        log_success "Backend 이미지 테스트 통과"
    else
        docker stop workith-backend-test || true
        error_exit "Backend 헬스체크 실패"
    fi
    
    docker stop workith-backend-test || true
    
    log_success "빌드 및 테스트 완료"
}

# Blue-Green 배포 (서비스 중단 최소화)
deploy_with_blue_green() {
    log_step "6. Blue-Green 배포 실행 중..."
    
    cd "$PROJECT_ROOT"
    
    # 현재 실행 중인 서비스들을 "Blue" 환경으로 간주
    log_info "현재 환경 상태 확인 중..."
    
    # 새로운 "Green" 환경으로 서비스 시작 (다른 포트 사용)
    log_info "Green 환경 서비스 시작 중..."
    
    # 새로운 백엔드를 다른 포트로 시작
    docker run -d \
        --name workith-backend-green \
        --network workith-network \
        -p 8083:8082 \
        -e SPRING_PROFILES_ACTIVE=aws-prod \
        --env-file .env \
        workith-mail-backend:latest || error_exit "Green 백엔드 시작 실패"
    
    # Green 환경 헬스체크
    log_info "Green 환경 헬스체크 중..."
    local max_attempts=30
    local attempt=1
    
    while [ $attempt -le $max_attempts ]; do
        if curl -s -f http://localhost:8083/actuator/health >/dev/null 2>&1; then
            log_success "Green 환경이 정상입니다."
            break
        fi
        
        if [ $attempt -eq $max_attempts ]; then
            docker stop workith-backend-green || true
            docker rm workith-backend-green || true
            error_exit "Green 환경 헬스체크 실패"
        fi
        
        log_info "Green 환경 대기 중... ($attempt/$max_attempts)"
        sleep 10
        ((attempt++))
    done
    
    # 트래픽 전환 (nginx 설정 업데이트)
    log_info "트래픽을 Green 환경으로 전환 중..."
    
    # Blue 환경 중지
    log_info "Blue 환경 중지 중..."
    docker-compose -f "$COMPOSE_FILE" stop backend
    
    # Green 환경을 Blue 위치로 이동
    docker stop workith-backend || true
    docker rm workith-backend || true
    docker run -d \
        --name workith-backend \
        --network workith-network \
        -p 8082:8082 \
        -e SPRING_PROFILES_ACTIVE=aws-prod \
        --env-file .env \
        workith-mail-backend:latest || error_exit "새 Backend 시작 실패"
    
    # Green 임시 컨테이너 정리
    docker stop workith-backend-green || true
    docker rm workith-backend-green || true
    
    # 나머지 서비스 업데이트
    log_info "나머지 서비스 업데이트 중..."
    docker-compose -f "$COMPOSE_FILE" up -d frontend nginx
    
    log_success "Blue-Green 배포 완료"
}

# 배포 후 검증
post_deployment_validation() {
    log_step "7. 배포 후 검증 실행 중..."
    
    # 서비스 헬스체크
    log_info "전체 서비스 헬스체크 중..."
    sleep 30  # 서비스 안정화 대기
    
    # 각 서비스별 헬스체크
    local services=("backend" "frontend" "postgres" "redis" "minio" "nginx")
    local failed_services=()
    
    for service in "${services[@]}"; do
        case "$service" in
            "backend")
                if ! curl -s -f http://localhost:8082/actuator/health >/dev/null; then
                    failed_services+=("$service")
                fi
                ;;
            "frontend")
                if ! curl -s -f http://localhost:3000/health >/dev/null; then
                    failed_services+=("$service")
                fi
                ;;
            "postgres")
                if ! docker exec workith-postgres pg_isready -U mail_user -d mail_db >/dev/null; then
                    failed_services+=("$service")
                fi
                ;;
            "redis")
                if ! docker exec workith-redis redis-cli ping >/dev/null; then
                    failed_services+=("$service")
                fi
                ;;
            "minio")
                if ! curl -s -f http://localhost:9000/minio/health/live >/dev/null; then
                    failed_services+=("$service")
                fi
                ;;
            "nginx")
                if ! curl -s -f http://localhost/health >/dev/null; then
                    failed_services+=("$service")
                fi
                ;;
        esac
    done
    
    if [ ${#failed_services[@]} -ne 0 ]; then
        error_exit "다음 서비스들의 헬스체크가 실패했습니다: ${failed_services[*]}"
    fi
    
    # 외부 접근 테스트 (HTTPS)
    log_info "외부 접근 테스트 중..."
    if ! curl -s -f https://workith.com/health >/dev/null 2>&1; then
        log_warning "외부 HTTPS 접근 테스트 실패 (DNS/SSL 확인 필요)"
    else
        log_success "외부 HTTPS 접근 정상"
    fi
    
    # 데이터베이스 연결 테스트
    log_info "데이터베이스 연결 테스트 중..."
    if ! docker exec workith-postgres psql -U mail_user -d mail_db -c "SELECT 1;" >/dev/null; then
        error_exit "데이터베이스 연결 테스트 실패"
    fi
    
    log_success "배포 후 검증 완료"
}

# 성능 모니터링 설정
setup_monitoring() {
    log_step "8. 모니터링 설정 중..."
    
    # CloudWatch 메트릭 전송
    if command -v aws &> /dev/null; then
        aws cloudwatch put-metric-data \
            --namespace "WorkithMail/Deployment" \
            --metric-data MetricName="ProductionDeployment",Value=1,Unit=Count \
            2>/dev/null || log_warning "CloudWatch 메트릭 전송 실패"
    fi
    
    # 알림 설정 활성화
    if [ -n "${SLACK_WEBHOOK_URL:-}" ]; then
        curl -X POST -H 'Content-type: application/json' \
            --data "{\"text\":\"✅ Workith Mail 프로덕션 배포 완료\\n**시간:** $(date)\\n**브랜치:** $BRANCH\"}" \
            "$SLACK_WEBHOOK_URL" 2>/dev/null || log_warning "Slack 알림 전송 실패"
    fi
    
    log_success "모니터링 설정 완료"
}

# 롤백 기능
rollback() {
    log_warning "프로덕션 환경 롤백을 시작합니다..."
    
    if [ ! -f "$ROLLBACK_DIR/latest_backup.txt" ]; then
        error_exit "롤백 정보를 찾을 수 없습니다."
    fi
    
    local backup_name=$(cat "$ROLLBACK_DIR/latest_backup.txt")
    
    read -p "백업 '$backup_name'으로 롤백하시겠습니까? (YES 입력): " confirmation
    if [ "$confirmation" != "YES" ]; then
        log_info "롤백이 취소되었습니다."
        exit 0
    fi
    
    log_step "롤백 실행 중..."
    
    # 서비스 중지
    cd "$PROJECT_ROOT"
    docker-compose -f "$COMPOSE_FILE" down
    
    # 이전 코드 상태로 복원
    if [ -f "$ROLLBACK_DIR/previous_commit.txt" ]; then
        local previous_commit=$(cat "$ROLLBACK_DIR/previous_commit.txt")
        git reset --hard "$previous_commit"
    fi
    
    # 환경 설정 복원
    if [ -f "$ROLLBACK_DIR/.env.backup" ]; then
        cp "$ROLLBACK_DIR/.env.backup" .env
    fi
    
    # 데이터베이스 복원
    if [ -f "$BACKUP_DIR/${backup_name}_db.sql" ]; then
        log_info "데이터베이스 복원 중..."
        docker-compose -f "$COMPOSE_FILE" up -d postgres
        sleep 10
        docker exec -i workith-postgres psql -U mail_user -d mail_db < "$BACKUP_DIR/${backup_name}_db.sql"
    fi
    
    # 서비스 재시작
    docker-compose -f "$COMPOSE_FILE" up -d
    
    log_success "롤백 완료"
}

# 정리 작업
cleanup() {
    log_step "9. 정리 작업 실행 중..."
    
    # 오래된 백업 삭제 (30일 이상)
    find "$BACKUP_DIR" -name "prod_backup_*" -mtime +30 -delete 2>/dev/null || true
    
    # 사용하지 않는 Docker 이미지 정리
    docker image prune -f
    
    # 오래된 로그 정리
    find "$PROJECT_ROOT/logs" -name "*.log*" -mtime +7 -delete 2>/dev/null || true
    
    log_success "정리 작업 완료"
}

# 메인 배포 프로세스
main() {
    local command="${1:-deploy}"
    
    case "$command" in
        "rollback")
            rollback
            ;;
        "deploy"|"")
            log_info "=== Workith Mail 프로덕션 배포 시작 ==="
            
            confirm_deployment
            pre_deployment_checks
            create_backup
            update_code
            validate_dependencies
            build_and_test
            deploy_with_blue_green
            post_deployment_validation
            setup_monitoring
            cleanup
            
            log_success "=== 프로덕션 배포 완료 ==="
            echo ""
            log_info "배포된 서비스 정보:"
            echo "- 애플리케이션: https://workith.com"
            echo "- API 상태: https://workith.com/actuator/health"
            echo "- 배포 시간: $(date)"
            ;;
        *)
            echo "사용법: $0 [deploy|rollback]"
            exit 1
            ;;
    esac
}

# 스크립트 실행
main "$@"