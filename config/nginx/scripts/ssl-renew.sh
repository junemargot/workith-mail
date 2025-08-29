#!/bin/bash

# Workith Mail - SSL 인증서 자동 갱신 스크립트
# Cron으로 실행되는 Let's Encrypt 인증서 갱신 스크립트

set -e

# 변수 설정
DOMAIN="dev.workith.com"
SSL_DIR="/opt/workith-mail/ssl"
LOG_FILE="/var/log/ssl-renew.log"
NGINX_CONTAINER="workith-nginx"
THRESHOLD_DAYS=30

# 로그 함수
log() {
    echo "$(date '+%Y-%m-%d %H:%M:%S') - $1" | tee -a "$LOG_FILE"
}

# 에러 처리 함수
error_exit() {
    log "ERROR: $1"
    # 실패 시 알림 (Slack, 이메일 등)
    # send_alert "SSL 인증서 갱신 실패: $1"
    exit 1
}

# 인증서 만료일 확인 함수
check_certificate_expiry() {
    if [ ! -f "$SSL_DIR/fullchain.pem" ]; then
        log "인증서 파일이 존재하지 않습니다: $SSL_DIR/fullchain.pem"
        return 1
    fi

    EXPIRY_DATE=$(openssl x509 -enddate -noout -in "$SSL_DIR/fullchain.pem" | cut -d= -f2)
    EXPIRY_EPOCH=$(date -d "$EXPIRY_DATE" +%s)
    CURRENT_EPOCH=$(date +%s)
    DAYS_UNTIL_EXPIRY=$(( (EXPIRY_EPOCH - CURRENT_EPOCH) / 86400 ))
    
    log "현재 인증서 만료까지 $DAYS_UNTIL_EXPIRY일 남았습니다."
    
    if [ $DAYS_UNTIL_EXPIRY -le $THRESHOLD_DAYS ]; then
        log "인증서 갱신이 필요합니다. (${THRESHOLD_DAYS}일 이하 남음)"
        return 0
    else
        log "인증서가 아직 유효합니다. 갱신을 건너뜁니다."
        return 1
    fi
}

# 갱신 알림 함수 (추후 구현)
send_alert() {
    local message="$1"
    # Slack 웹훅 또는 이메일 발송
    # curl -X POST -H 'Content-type: application/json' \
    #     --data "{\"text\":\"$message\"}" \
    #     "$SLACK_WEBHOOK_URL"
    log "알림: $message"
}

# 갱신 성공 알림
send_success_notification() {
    local expiry_date="$1"
    send_alert "✅ SSL 인증서가 성공적으로 갱신되었습니다. (만료일: $expiry_date)"
}

log "=== SSL 인증서 자동 갱신 시작 ==="

# Docker 서비스 확인
if ! docker info > /dev/null 2>&1; then
    error_exit "Docker가 실행되지 않았습니다."
fi

# 현재 인증서 상태 확인
if ! check_certificate_expiry; then
    log "인증서 갱신이 필요하지 않습니다."
    exit 0
fi

# 백업 생성
log "기존 인증서 백업 중..."
BACKUP_DIR="$SSL_DIR/backup/$(date +%Y%m%d_%H%M%S)"
mkdir -p "$BACKUP_DIR"
if [ -f "$SSL_DIR/fullchain.pem" ]; then
    cp "$SSL_DIR"/*.pem "$BACKUP_DIR/" || log "WARNING: 백업 생성에 실패했습니다."
fi

# Certbot으로 갱신 시도
log "Let's Encrypt 인증서 갱신 시도 중..."

# nginx 컨테이너가 80포트를 사용 중이면 잠시 중지
NGINX_RUNNING=false
if docker ps | grep -q "$NGINX_CONTAINER"; then
    log "nginx 컨테이너를 잠시 중지합니다..."
    docker stop "$NGINX_CONTAINER"
    NGINX_RUNNING=true
    sleep 5
fi

# Certbot 실행
if docker run --rm \
    -v "$SSL_DIR:/etc/letsencrypt:rw" \
    -v "/var/www/certbot:/var/www/certbot:rw" \
    -p 80:80 \
    certbot/certbot \
    renew \
    --standalone \
    --quiet; then
    
    log "Certbot 갱신이 성공했습니다."
    
    # 인증서 파일 복사
    if [ -f "$SSL_DIR/live/$DOMAIN/fullchain.pem" ]; then
        cp "$SSL_DIR/live/$DOMAIN/fullchain.pem" "$SSL_DIR/fullchain.pem"
        cp "$SSL_DIR/live/$DOMAIN/privkey.pem" "$SSL_DIR/privkey.pem"
        cp "$SSL_DIR/live/$DOMAIN/chain.pem" "$SSL_DIR/chain.pem"
        
        # 권한 설정
        chmod 644 "$SSL_DIR/fullchain.pem" "$SSL_DIR/chain.pem"
        chmod 600 "$SSL_DIR/privkey.pem"
        chown root:root "$SSL_DIR"/*.pem
        
        log "새 인증서 파일이 복사되었습니다."
        
        # 새 인증서 만료일 확인
        NEW_EXPIRY_DATE=$(openssl x509 -enddate -noout -in "$SSL_DIR/fullchain.pem" | cut -d= -f2)
        log "새 인증서 만료일: $NEW_EXPIRY_DATE"
        
    else
        error_exit "갱신된 인증서 파일을 찾을 수 없습니다."
    fi
else
    error_exit "Certbot 갱신에 실패했습니다."
fi

# nginx 컨테이너 재시작
if [ "$NGINX_RUNNING" = true ]; then
    log "nginx 컨테이너를 재시작합니다..."
    cd /opt/workith-mail
    docker-compose -f docker-compose.aws-dev.yml up -d nginx
    
    # nginx 설정 테스트 및 리로드
    sleep 10
    if docker exec "$NGINX_CONTAINER" nginx -t; then
        docker exec "$NGINX_CONTAINER" nginx -s reload
        log "nginx가 성공적으로 재시작되고 설정이 다시 로드되었습니다."
    else
        error_exit "nginx 설정에 오류가 있습니다."
    fi
fi

# 갱신 확인
log "SSL 인증서 갱신 확인 중..."
sleep 15

# HTTPS 연결 테스트
if timeout 30 curl -s -I "https://$DOMAIN/health" | grep -q "200"; then
    log "✅ HTTPS 연결이 정상적으로 작동합니다."
    
    # 성공 알림
    NEW_EXPIRY_DATE=$(openssl x509 -enddate -noout -in "$SSL_DIR/fullchain.pem" | cut -d= -f2)
    send_success_notification "$NEW_EXPIRY_DATE"
    
else
    error_exit "HTTPS 연결 테스트에 실패했습니다."
fi

# 오래된 백업 정리 (30일 이상)
log "오래된 백업 정리 중..."
find "$SSL_DIR/backup" -type d -mtime +30 -exec rm -rf {} + 2>/dev/null || true

log "=== SSL 인증서 자동 갱신 완료 ==="
log "다음 자동 갱신 확인: $(date -d '+1 day' '+%Y-%m-%d %H:%M:%S')"