#!/bin/bash

# Workith Mail - SSL 인증서 설정 스크립트
# Let's Encrypt를 사용한 SSL 인증서 자동 발급 및 갱신

set -e

# 변수 설정
DOMAIN="dev.workith.com"
EMAIL="admin@workith.com"
NGINX_CONTAINER="workith-nginx"
CERTBOT_CONTAINER="certbot"
SSL_DIR="/opt/workith-mail/ssl"
WEBROOT_DIR="/var/www/certbot"

# 로그 함수
log() {
    echo "$(date '+%Y-%m-%d %H:%M:%S') - $1"
}

# 에러 처리 함수
error_exit() {
    log "ERROR: $1"
    exit 1
}

log "=== Workith Mail SSL 인증서 설정 시작 ==="

# 필요한 디렉토리 생성
log "SSL 디렉토리 설정 중..."
sudo mkdir -p "$SSL_DIR"
sudo mkdir -p "$WEBROOT_DIR"
sudo chown -R ec2-user:ec2-user "$SSL_DIR"
sudo chown -R www-data:www-data "$WEBROOT_DIR" 2>/dev/null || sudo chown -R nginx:nginx "$WEBROOT_DIR"

# Docker가 실행 중인지 확인
if ! docker info > /dev/null 2>&1; then
    error_exit "Docker가 실행되지 않았습니다. Docker를 시작해주세요."
fi

# 기존 SSL 인증서 확인
if [ -f "$SSL_DIR/fullchain.pem" ] && [ -f "$SSL_DIR/privkey.pem" ]; then
    log "기존 SSL 인증서가 발견되었습니다."
    
    # 인증서 만료일 확인
    EXPIRY_DATE=$(openssl x509 -enddate -noout -in "$SSL_DIR/fullchain.pem" | cut -d= -f2)
    EXPIRY_EPOCH=$(date -d "$EXPIRY_DATE" +%s)
    CURRENT_EPOCH=$(date +%s)
    DAYS_UNTIL_EXPIRY=$(( (EXPIRY_EPOCH - CURRENT_EPOCH) / 86400 ))
    
    log "인증서 만료까지 $DAYS_UNTIL_EXPIRY일 남았습니다."
    
    if [ $DAYS_UNTIL_EXPIRY -gt 30 ]; then
        log "인증서가 아직 유효합니다. 갱신을 건너뜁니다."
        exit 0
    else
        log "인증서 갱신이 필요합니다."
    fi
else
    log "SSL 인증서가 없습니다. 새로 발급받습니다."
fi

# nginx가 실행 중인지 확인하고 잠시 중지
if docker ps | grep -q "$NGINX_CONTAINER"; then
    log "nginx 컨테이너를 잠시 중지합니다..."
    docker stop "$NGINX_CONTAINER" || true
fi

# Let's Encrypt 인증서 발급/갱신
log "Let's Encrypt 인증서 발급/갱신 중..."

# Certbot을 사용하여 인증서 발급
docker run --rm \
    -v "$SSL_DIR:/etc/letsencrypt:rw" \
    -v "$WEBROOT_DIR:/var/www/certbot:rw" \
    -p 80:80 \
    certbot/certbot \
    certonly \
    --standalone \
    --email "$EMAIL" \
    --agree-tos \
    --no-eff-email \
    --force-renewal \
    -d "$DOMAIN" || error_exit "인증서 발급/갱신에 실패했습니다."

# 인증서 파일을 nginx가 읽을 수 있는 위치로 복사
log "인증서 파일 복사 중..."
if [ -f "$SSL_DIR/live/$DOMAIN/fullchain.pem" ]; then
    sudo cp "$SSL_DIR/live/$DOMAIN/fullchain.pem" "$SSL_DIR/fullchain.pem"
    sudo cp "$SSL_DIR/live/$DOMAIN/privkey.pem" "$SSL_DIR/privkey.pem"
    sudo cp "$SSL_DIR/live/$DOMAIN/chain.pem" "$SSL_DIR/chain.pem"
    
    # 권한 설정
    sudo chmod 644 "$SSL_DIR/fullchain.pem"
    sudo chmod 644 "$SSL_DIR/chain.pem"
    sudo chmod 600 "$SSL_DIR/privkey.pem"
    sudo chown root:root "$SSL_DIR"/*.pem
    
    log "인증서 파일이 성공적으로 복사되었습니다."
else
    error_exit "인증서 파일을 찾을 수 없습니다."
fi

# nginx 컨테이너 재시작
log "nginx 컨테이너를 재시작합니다..."
cd /opt/workith-mail
docker-compose -f docker-compose.aws-dev.yml up -d nginx || error_exit "nginx 컨테이너 시작에 실패했습니다."

# nginx 설정 테스트
sleep 5
if docker exec "$NGINX_CONTAINER" nginx -t; then
    log "nginx 설정이 유효합니다."
    docker exec "$NGINX_CONTAINER" nginx -s reload
    log "nginx 설정이 다시 로드되었습니다."
else
    error_exit "nginx 설정에 오류가 있습니다."
fi

# SSL 인증서 검증
log "SSL 인증서 검증 중..."
sleep 10

# HTTPS 연결 테스트
if curl -s -I "https://$DOMAIN/health" | grep -q "200"; then
    log "✅ HTTPS 연결이 성공적으로 작동합니다."
else
    log "⚠️  HTTPS 연결 테스트에 실패했습니다. 설정을 확인해주세요."
fi

# 인증서 정보 출력
log "인증서 정보:"
openssl x509 -in "$SSL_DIR/fullchain.pem" -text -noout | grep -E "(Subject:|Issuer:|Not Before:|Not After:)"

log "=== SSL 인증서 설정 완료 ==="
log "도메인: $DOMAIN"
log "인증서 위치: $SSL_DIR"
log "다음 갱신 예정일: $(date -d '+60 days' '+%Y-%m-%d')"

# Cron 작업 등록 (자동 갱신)
CRON_COMMAND="0 12 * * * /opt/workith-mail/nginx/scripts/ssl-renew.sh >> /var/log/ssl-renew.log 2>&1"
if ! crontab -l 2>/dev/null | grep -q "ssl-renew.sh"; then
    log "SSL 인증서 자동 갱신 cron 작업을 등록합니다..."
    (crontab -l 2>/dev/null; echo "$CRON_COMMAND") | crontab -
    log "자동 갱신이 매일 12시에 실행되도록 설정되었습니다."
fi

log "SSL 설정이 완료되었습니다. https://$DOMAIN 으로 접속해보세요."