#!/bin/bash

# wrkth.in 도메인용 Nginx 및 SSL 인증서 설정 스크립트
# Amazon Linux 2023 / EC2에서 실행

echo "================================================"
echo "Nginx 설치 및 wrkth.in SSL 인증서 설정"
echo "================================================"

# 색상 정의
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# 1. Nginx 설치
echo -e "\n${YELLOW}1. Nginx 설치${NC}"
if ! command -v nginx &> /dev/null; then
    echo "Nginx 설치 중..."
    sudo dnf install -y nginx
    sudo systemctl enable nginx
    sudo systemctl start nginx
    echo -e "${GREEN}✓ Nginx가 설치되었습니다${NC}"
else
    echo -e "${GREEN}✓ Nginx가 이미 설치되어 있습니다${NC}"
fi

# 2. Certbot 설치
echo -e "\n${YELLOW}2. Certbot 설치${NC}"
if ! command -v certbot &> /dev/null; then
    echo "Certbot 및 플러그인 설치 중..."
    sudo dnf install -y python3 augeas-libs
    sudo python3 -m venv /opt/certbot/
    sudo /opt/certbot/bin/pip install --upgrade pip
    sudo /opt/certbot/bin/pip install certbot certbot-nginx
    sudo ln -s /opt/certbot/bin/certbot /usr/bin/certbot 2>/dev/null
    echo -e "${GREEN}✓ Certbot이 설치되었습니다${NC}"
else
    echo -e "${GREEN}✓ Certbot이 이미 설치되어 있습니다${NC}"
fi

# 3. Nginx 기본 설정 백업
echo -e "\n${YELLOW}3. Nginx 기본 설정 백업${NC}"
if [ -f "/etc/nginx/nginx.conf" ]; then
    sudo cp /etc/nginx/nginx.conf /etc/nginx/nginx.conf.backup
    echo -e "${GREEN}✓ Nginx 기본 설정을 백업했습니다${NC}"
fi

# 4. Nginx 설정 디렉토리 생성
echo -e "\n${YELLOW}4. Nginx 설정 디렉토리 준비${NC}"
sudo mkdir -p /etc/nginx/conf.d
sudo mkdir -p /var/www/certbot
echo -e "${GREEN}✓ 디렉토리를 생성했습니다${NC}"

# 5. dev.wrkth.in 초기 설정 (HTTP only for Let's Encrypt)
echo -e "\n${YELLOW}5. Nginx 초기 설정 (HTTP)${NC}"

sudo tee /etc/nginx/conf.d/dev.wrkth.in.conf > /dev/null <<'EOF'
server {
    listen 80;
    listen [::]:80;
    server_name dev.wrkth.in wrkth.in www.wrkth.in mail.wrkth.in;

    # Let's Encrypt 검증용
    location /.well-known/acme-challenge/ {
        root /var/www/certbot;
        allow all;
    }

    # 임시 응답
    location / {
        return 200 'wrkth.in domain is being configured...';
        add_header Content-Type text/plain;
    }
}
EOF

echo -e "${GREEN}✓ HTTP 설정을 생성했습니다${NC}"

# 6. Nginx 설정 테스트 및 재시작
echo -e "\n${YELLOW}6. Nginx 설정 테스트${NC}"
sudo nginx -t
if [ $? -eq 0 ]; then
    echo -e "${GREEN}✓ Nginx 설정이 올바릅니다${NC}"
    sudo systemctl reload nginx
else
    echo -e "${RED}✗ Nginx 설정에 문제가 있습니다${NC}"
    sudo nginx -T
    exit 1
fi

# 7. 방화벽 설정
echo -e "\n${YELLOW}7. 방화벽 설정${NC}"
# HTTP와 HTTPS 포트 열기
sudo firewall-cmd --permanent --add-service=http 2>/dev/null
sudo firewall-cmd --permanent --add-service=https 2>/dev/null
sudo firewall-cmd --reload 2>/dev/null
echo -e "${GREEN}✓ 방화벽 설정 완료 (또는 이미 설정됨)${NC}"

# 8. Let's Encrypt SSL 인증서 발급
echo -e "\n${YELLOW}8. Let's Encrypt SSL 인증서 발급${NC}"
echo "도메인: dev.wrkth.in, wrkth.in, www.wrkth.in, mail.wrkth.in"

# DNS 확인
echo "DNS 레코드 확인 중..."
for domain in dev.wrkth.in wrkth.in www.wrkth.in mail.wrkth.in; do
    IP=$(dig +short $domain)
    if [ ! -z "$IP" ]; then
        echo -e "  ${GREEN}✓ $domain -> $IP${NC}"
    else
        echo -e "  ${RED}✗ $domain DNS 레코드 없음${NC}"
    fi
done

# 인증서 발급
sudo certbot certonly \
    --webroot \
    --webroot-path /var/www/certbot \
    --non-interactive \
    --agree-tos \
    --email admin@wrkth.in \
    --domains dev.wrkth.in,wrkth.in,www.wrkth.in,mail.wrkth.in

if [ $? -eq 0 ]; then
    echo -e "${GREEN}✓ SSL 인증서가 성공적으로 발급되었습니다${NC}"
    
    # 9. HTTPS를 포함한 전체 Nginx 설정 업데이트
    echo -e "\n${YELLOW}9. HTTPS를 포함한 Nginx 설정 업데이트${NC}"
    
sudo tee /etc/nginx/conf.d/dev.wrkth.in.conf > /dev/null <<'EOF'
# HTTP to HTTPS 리다이렉트
server {
    listen 80;
    listen [::]:80;
    server_name dev.wrkth.in wrkth.in www.wrkth.in mail.wrkth.in;

    location /.well-known/acme-challenge/ {
        root /var/www/certbot;
    }

    location / {
        return 301 https://$server_name$request_uri;
    }
}

# dev.wrkth.in 메인 서버
server {
    listen 443 ssl http2;
    listen [::]:443 ssl http2;
    server_name dev.wrkth.in;

    ssl_certificate /etc/letsencrypt/live/dev.wrkth.in/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/dev.wrkth.in/privkey.pem;
    
    ssl_protocols TLSv1.2 TLSv1.3;
    ssl_ciphers HIGH:!aNULL:!MD5;
    ssl_prefer_server_ciphers on;
    ssl_session_cache shared:SSL:10m;
    ssl_session_timeout 10m;
    
    add_header Strict-Transport-Security "max-age=31536000; includeSubDomains" always;
    add_header X-Frame-Options "SAMEORIGIN" always;
    add_header X-Content-Type-Options "nosniff" always;
    add_header X-XSS-Protection "1; mode=block" always;
    
    client_max_body_size 100M;
    
    location / {
        proxy_pass http://localhost:8082;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "upgrade";
        proxy_connect_timeout 60s;
        proxy_send_timeout 60s;
        proxy_read_timeout 60s;
    }
}

# wrkth.in과 www.wrkth.in을 dev.wrkth.in으로 리다이렉트
server {
    listen 443 ssl http2;
    listen [::]:443 ssl http2;
    server_name wrkth.in www.wrkth.in;

    ssl_certificate /etc/letsencrypt/live/dev.wrkth.in/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/dev.wrkth.in/privkey.pem;
    
    return 301 https://dev.wrkth.in$request_uri;
}

# mail.wrkth.in - MailHog UI
server {
    listen 443 ssl http2;
    listen [::]:443 ssl http2;
    server_name mail.wrkth.in;

    ssl_certificate /etc/letsencrypt/live/dev.wrkth.in/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/dev.wrkth.in/privkey.pem;
    
    ssl_protocols TLSv1.2 TLSv1.3;
    ssl_ciphers HIGH:!aNULL:!MD5;
    
    location / {
        proxy_pass http://localhost:8025;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
EOF

    echo -e "${GREEN}✓ HTTPS 설정을 업데이트했습니다${NC}"
    
    # Nginx 재시작
    sudo nginx -t && sudo systemctl reload nginx
    
else
    echo -e "${RED}✗ SSL 인증서 발급에 실패했습니다${NC}"
    echo "DNS 레코드가 전파되지 않았을 수 있습니다. 잠시 후 다시 시도해주세요."
    exit 1
fi

# 10. 자동 갱신 설정
echo -e "\n${YELLOW}10. 인증서 자동 갱신 설정${NC}"
# Crontab에 자동 갱신 추가
(sudo crontab -l 2>/dev/null | grep -v certbot; echo "0 0,12 * * * /usr/bin/certbot renew --quiet --post-hook 'systemctl reload nginx'") | sudo crontab -
echo -e "${GREEN}✓ 인증서 자동 갱신이 설정되었습니다${NC}"

# 11. 발급된 인증서 확인
echo -e "\n${YELLOW}11. 발급된 인증서 확인${NC}"
sudo certbot certificates

# 12. 상태 확인
echo -e "\n${YELLOW}12. 서비스 상태 확인${NC}"
sudo systemctl status nginx --no-pager | head -10

echo -e "\n${YELLOW}================================================${NC}"
echo -e "${GREEN}Nginx 및 SSL 인증서 설정이 완료되었습니다!${NC}"
echo -e "${YELLOW}================================================${NC}"

echo -e "\n다음 URL들이 HTTPS로 접근 가능합니다:"
echo "- https://dev.wrkth.in (메인 애플리케이션)"
echo "- https://wrkth.in (dev.wrkth.in으로 리다이렉트)"
echo "- https://www.wrkth.in (dev.wrkth.in으로 리다이렉트)"
echo "- https://mail.wrkth.in (MailHog UI)"

echo -e "\n${YELLOW}테스트 명령어:${NC}"
echo "curl -I https://dev.wrkth.in"
echo "curl -I https://mail.wrkth.in"