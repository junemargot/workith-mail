#!/bin/bash

# Workith Mail - 헬스체크 스크립트
# Docker 컨테이너 상태 모니터링 및 자동 복구

set -e

# 설정 변수
PROJECT_DIR="/opt/workith-mail"
COMPOSE_FILE="docker-compose.aws-dev.yml"
LOG_FILE="/opt/workith-mail/logs/health-check.log"
ALERT_THRESHOLD=3  # 연속 실패 시 알림
RESTART_THRESHOLD=5  # 연속 실패 시 재시작

# 상태 파일 디렉토리
STATUS_DIR="/tmp/workith-health"
mkdir -p "$STATUS_DIR"

# 로그 함수
log() {
    echo "$(date '+%Y-%m-%d %H:%M:%S') - $1" | tee -a "$LOG_FILE"
}

log_error() {
    echo "$(date '+%Y-%m-%d %H:%M:%S') - ERROR: $1" | tee -a "$LOG_FILE"
}

log_warning() {
    echo "$(date '+%Y-%m-%d %H:%M:%S') - WARNING: $1" | tee -a "$LOG_FILE"
}

# 실패 카운터 관리
get_failure_count() {
    local service="$1"
    local count_file="$STATUS_DIR/${service}_failures"
    if [ -f "$count_file" ]; then
        cat "$count_file"
    else
        echo "0"
    fi
}

increment_failure_count() {
    local service="$1"
    local count_file="$STATUS_DIR/${service}_failures"
    local current_count=$(get_failure_count "$service")
    echo $((current_count + 1)) > "$count_file"
}

reset_failure_count() {
    local service="$1"
    local count_file="$STATUS_DIR/${service}_failures"
    echo "0" > "$count_file"
}

# 알림 전송 (추후 Slack, 이메일 등으로 확장)
send_alert() {
    local service="$1"
    local message="$2"
    local severity="$3"
    
    log_error "ALERT [$severity] $service: $message"
    
    # Slack 웹훅이 설정되어 있으면 알림 전송
    if [ -n "${SLACK_WEBHOOK_URL:-}" ]; then
        curl -X POST -H 'Content-type: application/json' \
            --data "{\"text\":\"🚨 Workith Mail Alert [$severity]\\n**Service:** $service\\n**Message:** $message\\n**Time:** $(date)\"}" \
            "$SLACK_WEBHOOK_URL" 2>/dev/null || true
    fi
    
    # CloudWatch 메트릭 전송 (옵션)
    if command -v aws &> /dev/null; then
        aws cloudwatch put-metric-data \
            --namespace "WorkithMail/HealthCheck" \
            --metric-data MetricName="ServiceFailure",Value=1,Unit=Count,Dimensions=Service="$service" \
            2>/dev/null || true
    fi
}

# Docker 서비스 상태 확인
check_docker_service() {
    if ! systemctl is-active --quiet docker; then
        log_error "Docker 서비스가 중지되었습니다. 재시작 시도 중..."
        systemctl start docker || {
            send_alert "Docker" "Docker 서비스 시작 실패" "CRITICAL"
            return 1
        }
        sleep 10
        log "Docker 서비스가 재시작되었습니다."
    fi
    return 0
}

# 컨테이너 상태 확인
check_container_status() {
    local service="$1"
    local container_name="workith-$service"
    
    # 컨테이너 존재 여부 확인
    if ! docker ps -a --format "{{.Names}}" | grep -q "^${container_name}$"; then
        log_error "$service 컨테이너가 존재하지 않습니다."
        return 1
    fi
    
    # 컨테이너 실행 상태 확인
    local status=$(docker inspect --format="{{.State.Status}}" "$container_name" 2>/dev/null || echo "not_found")
    
    case "$status" in
        "running")
            return 0
            ;;
        "exited")
            log_warning "$service 컨테이너가 중지되었습니다. 재시작 시도 중..."
            cd "$PROJECT_DIR"
            docker-compose -f "$COMPOSE_FILE" start "$service" || return 1
            sleep 10
            return 0
            ;;
        *)
            log_error "$service 컨테이너 상태가 비정상입니다: $status"
            return 1
            ;;
    esac
}

# HTTP 헬스체크
check_http_health() {
    local service="$1"
    local url="$2"
    local expected_status="${3:-200}"
    local timeout="${4:-10}"
    
    local response=$(curl -s -o /dev/null -w "%{http_code}" --max-time "$timeout" "$url" 2>/dev/null || echo "000")
    
    if [ "$response" = "$expected_status" ]; then
        return 0
    else
        log_error "$service HTTP 헬스체크 실패: $url (응답 코드: $response)"
        return 1
    fi
}

# 데이터베이스 연결 확인
check_database_health() {
    local service="postgres"
    
    if docker exec workith-postgres pg_isready -U mail_user -d mail_db >/dev/null 2>&1; then
        return 0
    else
        log_error "PostgreSQL 데이터베이스 연결 실패"
        return 1
    fi
}

# Redis 연결 확인
check_redis_health() {
    local service="redis"
    
    if docker exec workith-redis redis-cli ping >/dev/null 2>&1; then
        return 0
    else
        log_error "Redis 연결 실패"
        return 1
    fi
}

# MinIO 상태 확인
check_minio_health() {
    local service="minio"
    
    if check_http_health "$service" "http://localhost:9000/minio/health/live" "200" 5; then
        return 0
    else
        return 1
    fi
}

# 개별 서비스 헬스체크
check_service_health() {
    local service="$1"
    local health_ok=true
    
    # 컨테이너 상태 확인
    if ! check_container_status "$service"; then
        health_ok=false
    fi
    
    # 서비스별 추가 헬스체크
    case "$service" in
        "backend")
            if ! check_http_health "$service" "http://localhost:8082/actuator/health" "200" 15; then
                health_ok=false
            fi
            ;;
        "frontend")
            if ! check_http_health "$service" "http://localhost:3000/health" "200" 10; then
                health_ok=false
            fi
            ;;
        "postgres")
            if ! check_database_health; then
                health_ok=false
            fi
            ;;
        "redis")
            if ! check_redis_health; then
                health_ok=false
            fi
            ;;
        "minio")
            if ! check_minio_health; then
                health_ok=false
            fi
            ;;
        "nginx")
            if ! check_http_health "$service" "http://localhost/health" "200" 5; then
                health_ok=false
            fi
            ;;
    esac
    
    # 결과 처리
    if [ "$health_ok" = true ]; then
        reset_failure_count "$service"
        return 0
    else
        increment_failure_count "$service"
        local failure_count=$(get_failure_count "$service")
        
        log_warning "$service 헬스체크 실패 (연속 실패: $failure_count회)"
        
        # 알림 임계값 확인
        if [ "$failure_count" -eq "$ALERT_THRESHOLD" ]; then
            send_alert "$service" "연속 $failure_count회 헬스체크 실패" "WARNING"
        fi
        
        # 재시작 임계값 확인
        if [ "$failure_count" -ge "$RESTART_THRESHOLD" ]; then
            log_error "$service 서비스 재시작 시도 중... (연속 실패: $failure_count회)"
            
            cd "$PROJECT_DIR"
            if docker-compose -f "$COMPOSE_FILE" restart "$service"; then
                log "$service 서비스가 재시작되었습니다."
                send_alert "$service" "서비스 자동 재시작 완료" "INFO"
                reset_failure_count "$service"
            else
                send_alert "$service" "서비스 재시작 실패" "CRITICAL"
            fi
        fi
        
        return 1
    fi
}

# 시스템 리소스 확인
check_system_resources() {
    # 메모리 사용률 확인 (90% 이상시 경고)
    local memory_usage=$(free | grep Mem | awk '{printf "%.0f", $3/$2 * 100.0}')
    if [ "$memory_usage" -gt 90 ]; then
        log_warning "높은 메모리 사용률: ${memory_usage}%"
        send_alert "System" "높은 메모리 사용률: ${memory_usage}%" "WARNING"
    fi
    
    # 디스크 사용률 확인 (85% 이상시 경고)
    local disk_usage=$(df / | tail -1 | awk '{print $5}' | sed 's/%//')
    if [ "$disk_usage" -gt 85 ]; then
        log_warning "높은 디스크 사용률: ${disk_usage}%"
        send_alert "System" "높은 디스크 사용률: ${disk_usage}%" "WARNING"
    fi
    
    # CPU 로드 평균 확인
    local load_avg=$(uptime | awk -F'load average:' '{ print $2 }' | awk '{ print $1 }' | sed 's/,//')
    local cpu_cores=$(nproc)
    local load_percentage=$(echo "$load_avg * 100 / $cpu_cores" | bc -l | cut -d. -f1)
    
    if [ "$load_percentage" -gt 80 ]; then
        log_warning "높은 CPU 로드: ${load_avg} (${load_percentage}%)"
        send_alert "System" "높은 CPU 로드: ${load_avg}" "WARNING"
    fi
}

# 로그 파일 크기 확인 및 정리
check_log_files() {
    # 로그 파일 크기 확인 (100MB 이상시 정리)
    find "$PROJECT_DIR/logs" -name "*.log" -size +100M -exec ls -lh {} \; | while read -r line; do
        local file=$(echo "$line" | awk '{print $NF}')
        log_warning "큰 로그 파일 발견: $file"
        
        # 로그 파일 압축 및 순환
        gzip "$file" 2>/dev/null || true
    done
    
    # 오래된 로그 파일 정리 (7일 이상)
    find "$PROJECT_DIR/logs" -name "*.log.gz" -mtime +7 -delete 2>/dev/null || true
}

# SSL 인증서 만료일 확인
check_ssl_certificate() {
    local ssl_cert="/opt/workith-mail/ssl/fullchain.pem"
    
    if [ -f "$ssl_cert" ]; then
        local expiry_date=$(openssl x509 -enddate -noout -in "$ssl_cert" | cut -d= -f2)
        local expiry_epoch=$(date -d "$expiry_date" +%s)
        local current_epoch=$(date +%s)
        local days_until_expiry=$(( (expiry_epoch - current_epoch) / 86400 ))
        
        if [ "$days_until_expiry" -le 7 ]; then
            log_warning "SSL 인증서 만료 임박: ${days_until_expiry}일 남음"
            send_alert "SSL" "인증서 만료 임박: ${days_until_expiry}일 남음" "WARNING"
        fi
    fi
}

# 메인 헬스체크 실행
main() {
    # 로그 파일 크기 제한 (50MB)
    if [ -f "$LOG_FILE" ] && [ $(stat -f%z "$LOG_FILE" 2>/dev/null || stat -c%s "$LOG_FILE" 2>/dev/null || echo 0) -gt 52428800 ]; then
        mv "$LOG_FILE" "${LOG_FILE}.old"
        gzip "${LOG_FILE}.old"
    fi
    
    log "=== 헬스체크 시작 ==="
    
    # Docker 서비스 확인
    if ! check_docker_service; then
        send_alert "Docker" "Docker 서비스 문제" "CRITICAL"
        exit 1
    fi
    
    # 프로젝트 디렉토리 확인
    if [ ! -d "$PROJECT_DIR" ] || [ ! -f "$PROJECT_DIR/$COMPOSE_FILE" ]; then
        log_error "프로젝트 디렉토리 또는 Docker Compose 파일이 없습니다."
        exit 1
    fi
    
    # 각 서비스 헬스체크
    local services=("nginx" "backend" "frontend" "postgres" "redis" "minio")
    local failed_services=()
    
    for service in "${services[@]}"; do
        if ! check_service_health "$service"; then
            failed_services+=("$service")
        fi
    done
    
    # 시스템 리소스 확인
    check_system_resources
    
    # 로그 파일 관리
    check_log_files
    
    # SSL 인증서 확인
    check_ssl_certificate
    
    # 결과 요약
    if [ ${#failed_services[@]} -eq 0 ]; then
        log "모든 서비스가 정상입니다."
    else
        log_warning "문제가 있는 서비스: ${failed_services[*]}"
    fi
    
    log "=== 헬스체크 완료 ==="
}

# 스크립트 실행
main "$@"