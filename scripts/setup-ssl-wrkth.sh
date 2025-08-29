#!/bin/bash

# wrkth.in 도메인용 SSL 인증서 설정 스크립트
# EC2 인스턴스에서 실행

echo "================================================"
echo "wrkth.in SSL 인증서 설정 시작"
echo "================================================"

# 색상 정의
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# 1. Certbot 설치 확인
echo -e "\n${YELLOW}1. Certbot 설치 확인${NC}"
if ! command -v certbot &> /dev/null; then
    echo "Certbot 설치 중..."
    sudo yum install -y certbot python3-certbot-nginx
else
    echo -e "${GREEN}✓ Certbot이 이미 설치되어 있습니다${NC}"
fi

# 2. 기존 인증서 백업
echo -e "\n${YELLOW}2. 기존 인증서 백업${NC}"
if [ -d "/etc/letsencrypt/live/dev.workith.com" ]; then
    sudo cp -r /etc/letsencrypt/live/dev.workith.com /etc/letsencrypt/live/dev.workith.com.backup
    echo -e "${GREEN}✓ 기존 인증서를 백업했습니다${NC}"
fi

# 3. Nginx 설정 파일 업데이트
echo -e "\n${YELLOW}3. Nginx 설정 파일 업데이트${NC}"

# dev.wrkth.in 설정 파일 생성
sudo tee /etc/nginx/conf.d/dev.wrkth.in.conf > /dev/null <<'EOF'
server {
    listen 80;
    listen [::]:80;
    server_name dev.wrkth.in wrkth.in www.wrkth.in mail.wrkth.in;

    # Let's Encrypt 검증용
    location /.well-known/acme-challenge/ {
        root /var/www/certbot;
    }

    # HTTP to HTTPS 리다이렉트
    location / {
        return 301 https://$server_name$request_uri;
    }
}

server {
    listen 443 ssl http2;
    listen [::]:443 ssl http2;
    server_name dev.wrkth.in;

    # SSL 인증서 경로 (Let's Encrypt 발급 후)
    ssl_certificate /etc/letsencrypt/live/dev.wrkth.in/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/dev.wrkth.in/privkey.pem;
    
    # SSL 보안 설정
    ssl_protocols TLSv1.2 TLSv1.3;
    ssl_ciphers HIGH:!aNULL:!MD5;
    ssl_prefer_server_ciphers on;
    ssl_session_cache shared:SSL:10m;
    ssl_session_timeout 10m;
    
    # 보안 헤더
    add_header Strict-Transport-Security "max-age=31536000; includeSubDomains" always;
    add_header X-Frame-Options "SAMEORIGIN" always;
    add_header X-Content-Type-Options "nosniff" always;
    add_header X-XSS-Protection "1; mode=block" always;
    
    # 프록시 설정
    location / {
        proxy_pass http://localhost:8082;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        
        # WebSocket 지원
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "upgrade";
        
        # 타임아웃 설정
        proxy_connect_timeout 60s;
        proxy_send_timeout 60s;
        proxy_read_timeout 60s;
    }
    
    # 정적 파일 캐싱
    location ~* \.(js|css|png|jpg|jpeg|gif|ico|svg|woff|woff2|ttf|eot)$ {
        proxy_pass http://localhost:8082;
        expires 30d;
        add_header Cache-Control "public, immutable";
    }
}

# 추가 도메인 서버 블록
server {
    listen 443 ssl http2;
    listen [::]:443 ssl http2;
    server_name wrkth.in www.wrkth.in;

    ssl_certificate /etc/letsencrypt/live/dev.wrkth.in/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/dev.wrkth.in/privkey.pem;
    
    # dev.wrkth.in으로 리다이렉트
    return 301 https://dev.wrkth.in$request_uri;
}

# mail.wrkth.in 서버 블록
server {
    listen 443 ssl http2;
    listen [::]:443 ssl http2;
    server_name mail.wrkth.in;

    ssl_certificate /etc/letsencrypt/live/dev.wrkth.in/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/dev.wrkth.in/privkey.pem;
    
    # 메일 서버 웹 인터페이스로 프록시
    location / {
        proxy_pass http://localhost:8025;  # MailHog UI
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
EOF

echo -e "${GREEN}✓ Nginx 설정 파일을 생성했습니다${NC}"

# 4. Certbot 디렉토리 생성
echo -e "\n${YELLOW}4. Certbot 디렉토리 생성${NC}"
sudo mkdir -p /var/www/certbot
echo -e "${GREEN}✓ Certbot 디렉토리를 생성했습니다${NC}"

# 5. Nginx 설정 테스트
echo -e "\n${YELLOW}5. Nginx 설정 테스트${NC}"
sudo nginx -t
if [ $? -eq 0 ]; then
    echo -e "${GREEN}✓ Nginx 설정이 올바릅니다${NC}"
    sudo systemctl reload nginx
else
    echo -e "${RED}✗ Nginx 설정에 문제가 있습니다${NC}"
    exit 1
fi

# 6. SSL 인증서 발급
echo -e "\n${YELLOW}6. Let's Encrypt SSL 인증서 발급${NC}"
echo "도메인: dev.wrkth.in, wrkth.in, www.wrkth.in, mail.wrkth.in"

# 인증서 발급 (도메인별로)
sudo certbot certonly \
    --nginx \
    --non-interactive \
    --agree-tos \
    --email admin@wrkth.in \
    --domains dev.wrkth.in,wrkth.in,www.wrkth.in,mail.wrkth.in

if [ $? -eq 0 ]; then
    echo -e "${GREEN}✓ SSL 인증서가 성공적으로 발급되었습니다${NC}"
else
    echo -e "${RED}✗ SSL 인증서 발급에 실패했습니다${NC}"
    echo "수동으로 발급 시도..."
    sudo certbot --nginx -d dev.wrkth.in -d wrkth.in -d www.wrkth.in -d mail.wrkth.in
fi

# 7. Nginx 재시작
echo -e "\n${YELLOW}7. Nginx 재시작${NC}"
sudo systemctl restart nginx
if [ $? -eq 0 ]; then
    echo -e "${GREEN}✓ Nginx가 재시작되었습니다${NC}"
else
    echo -e "${RED}✗ Nginx 재시작에 실패했습니다${NC}"
fi

# 8. 자동 갱신 설정
echo -e "\n${YELLOW}8. 인증서 자동 갱신 설정${NC}"
# Crontab에 자동 갱신 추가
(sudo crontab -l 2>/dev/null; echo "0 0,12 * * * certbot renew --quiet --post-hook 'systemctl reload nginx'") | sudo crontab -
echo -e "${GREEN}✓ 인증서 자동 갱신이 설정되었습니다${NC}"

# 9. 인증서 확인
echo -e "\n${YELLOW}9. 발급된 인증서 확인${NC}"
sudo certbot certificates

echo -e "\n${YELLOW}================================================${NC}"
echo -e "${GREEN}SSL 인증서 설정이 완료되었습니다!${NC}"
echo -e "${YELLOW}================================================${NC}"

echo -e "\n다음 URL들이 HTTPS로 접근 가능합니다:"
echo "- https://dev.wrkth.in (메인 애플리케이션)"
echo "- https://wrkth.in (dev.wrkth.in으로 리다이렉트)"
echo "- https://www.wrkth.in (dev.wrkth.in으로 리다이렉트)"
echo "- https://mail.wrkth.in (MailHog UI)"

echo -e "\n${YELLOW}SSL 인증서 테스트:${NC}"
echo "curl -I https://dev.wrkth.in"
curl -I https://dev.wrkth.in 2>/dev/null | head -n 1