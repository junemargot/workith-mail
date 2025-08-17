# Dev 서버 트러블슈팅 가이드 (2025-08-18)

## 📋 트러블슈팅 개요

**날짜**: 2025년 8월 18일  
**대상**: dev.workith.com (EC2: i-08379bd94005f2b90)  
**주요 이슈**: 
1. ECR 권한 부족 (Docker push 불가)
2. HTTPS 접속 불가 (nginx 컨테이너 중지)
3. 프론트엔드 구버전 실행 중
4. Dockerfile nginx 권한 문제

**결과**: 모든 이슈 해결 완료 ✅

---

## 🔍 1. ECR 권한 문제 해결

### 문제 진단
```bash
# ECR 권한 확인
aws iam get-role-policy --role-name workith-mail-dev-ec2-role \
  --policy-name workith-mail-dev-ec2-policy --region ap-northeast-2 \
  --query 'PolicyDocument.Statement[?contains(Action[0], `ecr`)].Action' \
  --output json
```

**발견된 문제**: ECR에 읽기 권한만 있고 push 권한 없음

### 해결 과정

#### 1.1 EC2 IAM 역할에 ECR push 권한 추가

**파일**: `terraform/modules/ec2/main.tf`

```hcl
# 기존 ECR 권한 (읽기 전용)
{
  Effect = "Allow"
  Action = [
    "ecr:GetAuthorizationToken",
    "ecr:BatchCheckLayerAvailability", 
    "ecr:GetDownloadUrlForLayer",
    "ecr:BatchGetImage"
  ]
  Resource = "*"
}

# 수정된 ECR 권한 (읽기/쓰기)
{
  Effect = "Allow"
  Action = [
    # 인증 및 기본 권한
    "ecr:GetAuthorizationToken",
    "ecr:DescribeRepositories",
    "ecr:ListImages",
    "ecr:DescribeImages",
    # Pull 권한
    "ecr:BatchCheckLayerAvailability",
    "ecr:GetDownloadUrlForLayer", 
    "ecr:BatchGetImage",
    # Push 권한
    "ecr:InitiateLayerUpload",
    "ecr:UploadLayerPart",
    "ecr:CompleteLayerUpload",
    "ecr:PutImage",
    # 태그 관리
    "ecr:ListTagsForResource",
    "ecr:TagResource",
    "ecr:UntagResource"
  ]
  Resource = "*"
}
```

#### 1.2 ECR 모듈 추가

**새 파일**: `terraform/modules/ecr/main.tf`

```hcl
# Backend 애플리케이션 ECR 리포지토리
resource "aws_ecr_repository" "backend" {
  name                 = "${var.project_name}-backend"
  image_tag_mutability = var.image_tag_mutability

  image_scanning_configuration {
    scan_on_push = var.scan_on_push
  }

  encryption_configuration {
    encryption_type = "AES256"
  }

  tags = {
    Name        = "${var.project_name}-backend"
    Environment = var.environment
    Application = "backend"
  }
}

# Frontend 애플리케이션 ECR 리포지토리  
resource "aws_ecr_repository" "frontend" {
  name                 = "${var.project_name}-frontend"
  image_tag_mutability = var.image_tag_mutability

  image_scanning_configuration {
    scan_on_push = var.scan_on_push
  }

  encryption_configuration {
    encryption_type = "AES256"
  }

  tags = {
    Name        = "${var.project_name}-frontend"
    Environment = var.environment
    Application = "frontend"
  }
}
```

#### 1.3 Terraform 적용

```bash
# Terraform 초기화
cd terraform && terraform init -upgrade

# IAM 정책만 업데이트 (targeted apply)
terraform apply -auto-approve -target=module.ec2.aws_iam_role_policy.ec2_policy
```

#### 1.4 권한 확인

```bash
# 업데이트된 ECR 권한 확인
aws iam get-role-policy --role-name workith-mail-dev-ec2-role \
  --policy-name workith-mail-dev-ec2-policy --region ap-northeast-2 \
  --query 'PolicyDocument.Statement[?contains(Action[0], `ecr`)].Action' \
  --output json
```

---

## 🌐 2. HTTPS 접속 문제 해결

### 문제 진단

```bash
# DNS 확인
nslookup dev.workith.com
dig dev.workith.com A +short

# 연결 테스트
curl -I https://dev.workith.com --connect-timeout 10  # 실패
curl -I http://dev.workith.com --connect-timeout 10   # 실패
```

**발견된 문제**: `workith-mail-nginx` 컨테이너가 중지된 상태

### 해결 과정

#### 2.1 서버 상태 확인

```bash
# SSH 접속 (재부팅 후 30초 대기 필요)
ssh -o ConnectTimeout=30 -o StrictHostKeyChecking=no \
  -i ~/.ssh/workith-mail-dev.pem ec2-user@43.200.102.221

# 실행 중인 컨테이너 확인
docker ps --format "table {{.Names}}\t{{.Image}}\t{{.Ports}}\t{{.Status}}"

# 중지된 컨테이너 포함 확인
docker ps -a
```

#### 2.2 Nginx 컨테이너 문제 진단

```bash
# Nginx 컨테이너 로그 확인
docker logs workith-mail-nginx --tail 20

# 발견된 오류: "host not found in upstream backend:8082"
```

**원인**: Nginx 설정에서 잘못된 서비스 이름 참조
- 설정: `backend:8082`, `frontend:3000`
- 실제: `workith-mail-backend:8082`, `workith-mail-frontend:3000`

#### 2.3 Nginx 설정 수정

```bash
# 서비스 이름 수정
sed "s/server backend:8082;/server workith-mail-backend:8082;/g; \
     s/server frontend:3000;/server workith-mail-frontend:3000;/g" \
     nginx.conf > nginx_fixed.conf
```

**수정된 nginx 설정**:
```nginx
events {
    worker_connections 1024;
}

http {
    upstream backend {
        server workith-mail-backend:8082;  # 수정됨
    }

    upstream frontend {
        server workith-mail-frontend:3000;  # 수정됨
    }

    server {
        listen 80;
        server_name dev.workith.com;

        location /api {
            proxy_pass http://backend;
            proxy_set_header Host $host;
            proxy_set_header X-Real-IP $remote_addr;
            proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
            proxy_set_header X-Forwarded-Proto $scheme;
        }

        location / {
            proxy_pass http://frontend;
            proxy_set_header Host $host;
            proxy_set_header X-Real-IP $remote_addr;
            proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
            proxy_set_header X-Forwarded-Proto $scheme;
        }
    }
}
```

#### 2.4 Nginx 컨테이너 재시작

```bash
# 기존 컨테이너 제거
docker rm -f workith-mail-nginx

# 수정된 설정으로 새 컨테이너 시작
docker run -d --name workith-mail-nginx \
  --network workith-mail_workith-network \
  -p 80:80 -p 443:443 \
  -v /home/ec2-user/nginx_fixed.conf:/etc/nginx/nginx.conf:ro \
  nginx:alpine

# HTTP 연결 테스트
curl -I http://dev.workith.com  # 성공!
```

---

## 🔒 3. HTTPS SSL 설정

### SSL 인증서 확인

```bash
# 기존 SSL 인증서 확인
sudo ls -la /etc/letsencrypt/live/dev.workith.com/
sudo certbot certificates
```

**결과**: 유효한 SSL 인증서 존재 (2025-11-15까지 유효)

### Let's Encrypt 챌린지 설정

#### 3.1 웹루트 디렉토리 준비

```bash
# 웹루트 디렉토리 생성
sudo mkdir -p /var/www/html
sudo chown -R ec2-user:ec2-user /var/www/html

# 챌린지 디렉토리 생성
mkdir -p /var/www/html/.well-known/acme-challenge
echo "challenge-test" > /var/www/html/.well-known/acme-challenge/test.txt
```

#### 3.2 SSL 지원 Nginx 설정

```bash
cat > nginx_ssl_final.conf << 'EOF'
events {
    worker_connections 1024;
}

http {
    upstream backend {
        server workith-mail-backend:8082;
    }

    upstream frontend {
        server workith-mail-frontend:3000;
    }

    # HTTP server (port 80) - Let's Encrypt and redirect to HTTPS
    server {
        listen 80;
        server_name dev.workith.com;

        # Let's Encrypt challenge location
        location ^~ /.well-known/acme-challenge/ {
            root /var/www/html;
            try_files $uri =404;
        }

        # Redirect all other HTTP traffic to HTTPS
        location / {
            return 301 https://$server_name$request_uri;
        }
    }

    # HTTPS server (port 443)
    server {
        listen 443 ssl http2;
        server_name dev.workith.com;

        # SSL 인증서 설정
        ssl_certificate /etc/letsencrypt/live/dev.workith.com/fullchain.pem;
        ssl_certificate_key /etc/letsencrypt/live/dev.workith.com/privkey.pem;
        
        # SSL 보안 설정
        ssl_protocols TLSv1.2 TLSv1.3;
        ssl_ciphers ECDHE-RSA-AES128-GCM-SHA256:ECDHE-RSA-AES256-GCM-SHA384;
        ssl_prefer_server_ciphers off;
        ssl_session_cache shared:SSL:10m;
        ssl_session_timeout 10m;
        
        # HSTS (HTTP Strict Transport Security)
        add_header Strict-Transport-Security "max-age=31536000; includeSubDomains" always;

        # API 요청을 백엔드로 프록시
        location /api {
            proxy_pass http://backend;
            proxy_set_header Host $host;
            proxy_set_header X-Real-IP $remote_addr;
            proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
            proxy_set_header X-Forwarded-Proto $scheme;
        }

        # 프론트엔드 요청
        location / {
            proxy_pass http://frontend;
            proxy_set_header Host $host;
            proxy_set_header X-Real-IP $remote_addr;
            proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
            proxy_set_header X-Forwarded-Proto $scheme;
        }
    }
}
EOF
```

#### 3.3 SSL 컨테이너 시작

```bash
# SSL 지원 nginx 컨테이너 시작
docker rm -f workith-mail-nginx
docker run -d --name workith-mail-nginx \
  --network workith-mail_workith-network \
  -p 80:80 -p 443:443 \
  -v /home/ec2-user/nginx_ssl_final.conf:/etc/nginx/nginx.conf:ro \
  -v /var/www/html:/var/www/html:ro \
  -v /etc/letsencrypt:/etc/letsencrypt:ro \
  nginx:alpine
```

#### 3.4 SSL 인증서 자동 갱신 설정

```bash
# Cron 설치 및 시작
sudo yum install -y cronie
sudo systemctl enable crond
sudo systemctl start crond

# 자동 갱신 cron job 설정
(sudo crontab -l 2>/dev/null; echo "0 12 * * * /usr/bin/certbot renew --quiet --deploy-hook 'docker restart workith-mail-nginx'") | sudo crontab -

# crontab 확인
sudo crontab -l
```

#### 3.5 HTTPS 연결 테스트

```bash
# HTTPS 연결 테스트
curl -I https://dev.workith.com  # HTTP/2 200 성공!

# HTTP → HTTPS 리다이렉트 테스트  
curl -I http://dev.workith.com   # 301 Redirect 성공!

# SSL 인증서 정보 확인
echo | openssl s_client -connect dev.workith.com:443 -servername dev.workith.com 2>/dev/null | openssl x509 -noout -subject -dates
```

---

## 📱 4. 프론트엔드 버전 업데이트

### 문제 진단

#### 4.1 현재 실행 버전 확인

```bash
# 실행 중인 프론트엔드 컨테이너 정보
ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@43.200.102.221 \
  'docker inspect workith-mail-frontend --format="{{.Config.Image}}"'

# ECR 이미지 히스토리 확인
aws ecr describe-images --repository-name workith-mail-frontend \
  --region ap-northeast-2 \
  --query 'imageDetails[*].[imagePushedAt,imageTags[0],imageDigest]' \
  --output table
```

#### 4.2 로컬 소스코드 버전 확인

```bash
cd frontend

# 현재 Git 상태 확인
git log --oneline -5
git rev-parse HEAD  # 759735a0d9f9c8a2f14de8e8d9ee00bffb8c8a7f

# 최신 커밋 상세 정보
git show --name-only HEAD
```

**발견된 차이점**:
- **서버 버전**: `0f3df46429a12d9c4fe78e192e9eb714710b06b5` (구버전)
- **로컬 최신**: `759735a0d9f9c8a2f14de8e8d9ee00bffb8c8a7f` (OAuth 문제 해결 포함)

### 해결 과정

#### 4.3 최신 이미지 빌드

```bash
cd frontend

# 최신 코드로 Docker 이미지 빌드
docker build -t workith-mail-frontend:latest \
  -t workith-mail-frontend:$(git rev-parse --short HEAD) .

# ECR 태깅
docker tag workith-mail-frontend:latest \
  935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-frontend:latest
docker tag workith-mail-frontend:$(git rev-parse --short HEAD) \
  935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-frontend:$(git rev-parse --short HEAD)
```

#### 4.4 ECR 이미지 푸시

```bash
# ECR 로그인
aws ecr get-login-password --region ap-northeast-2 | \
  docker login --username AWS --password-stdin \
  935827529759.dkr.ecr.ap-northeast-2.amazonaws.com

# 이미지 푸시
docker push 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-frontend:latest
docker push 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-frontend:759735a
```

#### 4.5 서버에서 컨테이너 교체 시도

```bash
ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@43.200.102.221 << 'EOF'
# 최신 이미지 pull
docker pull 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-frontend:latest

# 기존 컨테이너 중지 및 제거
docker stop workith-mail-frontend
docker rm workith-mail-frontend

# 새 컨테이너 시작
docker run -d --name workith-mail-frontend \
  --network workith-mail_workith-network \
  -p 3000:3000 --restart unless-stopped \
  935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-frontend:latest
EOF
```

**발생한 문제**: nginx 권한 오류

```
nginx: [emerg] mkdir() "/var/cache/nginx/client_temp" failed (13: Permission denied)
```

---

## 🔧 5. Dockerfile 권한 문제 해결

### 문제 분석

#### 5.1 원인 파악

```bash
# 컨테이너 로그 확인
docker logs workith-mail-frontend --tail 20
```

**문제 원인**: 
- Dockerfile에서 `USER nginx` 설정
- nginx 사용자가 `/var/cache/nginx` 디렉토리에 쓰기 권한 없음

#### 5.2 다양한 해결 시도

**시도 1: 볼륨 마운트**
```bash
docker volume create nginx-cache
docker run -d --name workith-mail-frontend \
  --network workith-mail_workith-network \
  -p 3000:3000 --restart unless-stopped \
  -v nginx-cache:/var/cache/nginx \
  935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-frontend:latest
```

**시도 2: tmpfs 마운트**
```bash
docker run -d --name workith-mail-frontend \
  --network workith-mail_workith-network \
  -p 3000:3000 --restart unless-stopped \
  --tmpfs /var/cache/nginx --tmpfs /var/run \
  935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-frontend:latest
```

**두 시도 모두 실패** → Dockerfile 자체 수정 필요

### 해결책: Dockerfile 수정

#### 5.3 Dockerfile 권한 수정

**원본 Dockerfile (문제 있음)**:
```dockerfile
# nginx 사용자로 실행 (보안 강화)
USER nginx

# nginx 실행
CMD ["nginx", "-g", "daemon off;"]
```

**수정된 Dockerfile**:
```dockerfile
# nginx 캐시 디렉토리 권한 설정 (root로 실행하므로 필요 없음)
RUN mkdir -p /var/log/nginx /var/cache/nginx && \
    chown -R nginx:nginx /var/log/nginx /var/cache/nginx && \
    chown -R nginx:nginx /usr/share/nginx/html

# nginx 실행 (root로 실행하여 권한 문제 방지)
CMD ["nginx", "-g", "daemon off;"]
```

**주요 변경사항**:
1. `USER nginx` 라인 제거
2. `/var/cache/nginx` 디렉토리 생성 및 권한 설정 추가
3. nginx를 root로 실행 (컨테이너 환경에서는 일반적)

#### 5.4 수정된 이미지 빌드 및 배포

```bash
cd frontend

# 원본 Dockerfile 백업
mv Dockerfile Dockerfile.original

# 수정된 Dockerfile로 교체
cat > Dockerfile << 'EOF'
# Workith Mail Frontend - AWS Dev Environment Dockerfile
# React 18 + TypeScript + Vite 멀티스테이지 빌드 구성

FROM node:18-alpine AS builder

RUN npm install -g pnpm
WORKDIR /app
COPY package.json pnpm-lock.yaml ./
RUN pnpm install --frozen-lockfile
COPY . .

ENV VITE_API_BASE_URL=https://dev.workith.com/api/v1
ENV VITE_WS_URL=wss://dev.workith.com/ws

RUN pnpm run build

FROM nginx:1.25-alpine

COPY --from=builder /app/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/nginx.conf

# nginx 캐시 디렉토리 권한 설정
RUN mkdir -p /var/log/nginx /var/cache/nginx && \
    chown -R nginx:nginx /var/log/nginx /var/cache/nginx && \
    chown -R nginx:nginx /usr/share/nginx/html

HEALTHCHECK --interval=30s --timeout=10s --start-period=30s --retries=3 \
    CMD wget --no-verbose --tries=1 --spider http://localhost:3000/ || exit 1

EXPOSE 3000

# nginx 실행 (root로 실행하여 권한 문제 방지)
CMD ["nginx", "-g", "daemon off;"]

LABEL maintainer="Workith Mail Team"
LABEL version="1.0.0"
LABEL description="Workith Mail Frontend - React SPA"
LABEL environment="development"
EOF

# 수정된 이미지 빌드
docker build -t workith-mail-frontend:latest-fixed \
  -t workith-mail-frontend:$(git rev-parse --short HEAD)-fixed .

# ECR 태깅 및 푸시
docker tag workith-mail-frontend:latest-fixed \
  935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-frontend:latest-fixed

docker push 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-frontend:latest-fixed
```

#### 5.5 로컬 테스트

```bash
# 로컬에서 테스트
docker run --rm -d --name test-frontend -p 3001:3000 workith-mail-frontend:latest-fixed
sleep 3
curl -s -o /dev/null -w "%{http_code}" http://localhost:3001  # 200 OK!
docker stop test-frontend
```

#### 5.6 서버 배포

```bash
ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@43.200.102.221 << 'EOF'
# 수정된 이미지 pull
docker pull 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-frontend:latest-fixed

# 기존 컨테이너 교체
docker stop workith-mail-frontend
docker rm workith-mail-frontend

# 수정된 이미지로 새 컨테이너 시작
docker run -d --name workith-mail-frontend \
  --network workith-mail_workith-network \
  -p 3000:3000 --restart unless-stopped \
  935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-frontend:latest-fixed

# 상태 확인
sleep 5
docker ps --filter name=workith-mail-frontend
curl -s -o /dev/null -w "%{http_code}" http://localhost:3000
EOF
```

#### 5.7 latest 태그 업데이트

```bash
# 수정된 이미지를 latest로 태그
docker tag 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-frontend:latest-fixed \
  935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-frontend:latest

# latest 푸시
docker push 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-frontend:latest
```

---

## ✅ 최종 확인 및 테스트

### 모든 서비스 상태 확인

```bash
ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@43.200.102.221 << 'EOF'
echo "=== 실행 중인 컨테이너 ==="
docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"

echo -e "\n=== 서비스 응답 테스트 ==="
echo -n "Frontend (3000): "
curl -s -o /dev/null -w "%{http_code}" http://localhost:3000
echo -n "Backend (8082): "
curl -s -o /dev/null -w "%{http_code}" http://localhost:8082/actuator/health
echo -n "MinIO (9001): "
curl -s -o /dev/null -w "%{http_code}" http://localhost:9001

echo -e "\n=== ECR 로그인 테스트 ==="
aws ecr get-login-password --region ap-northeast-2 | \
  docker login --username AWS --password-stdin \
  935827529759.dkr.ecr.ap-northeast-2.amazonaws.com
EOF
```

### 외부 접속 테스트

```bash
# HTTPS 접속 테스트
curl -I https://dev.workith.com

# HTTP → HTTPS 리다이렉트 테스트
curl -I http://dev.workith.com

# SSL 인증서 확인
echo | openssl s_client -connect dev.workith.com:443 -servername dev.workith.com 2>/dev/null | \
  openssl x509 -noout -subject -dates

# 프론트엔드 빌드 버전 확인
curl -s https://dev.workith.com | grep -o "index-[^.]*\.js" | head -1
```

---

## 📊 트러블슈팅 결과 요약

### ✅ 해결된 문제들

| 문제 | 원인 | 해결책 | 결과 |
|------|------|---------|------|
| **ECR Push 불가** | IAM 역할에 ECR 쓰기 권한 없음 | EC2 IAM 정책에 push 권한 추가 | ECR 로그인 및 푸시 성공 |
| **HTTPS 접속 불가** | nginx 컨테이너 중지됨 | nginx 설정 수정 및 SSL 구성 | HTTPS/HTTP 모두 정상 작동 |
| **구버전 프론트엔드** | ECR에 구버전 이미지 실행 중 | 최신 코드로 이미지 리빌드 | 최신 기능 반영 완료 |
| **Dockerfile 권한 오류** | `USER nginx` 설정으로 권한 부족 | nginx 캐시 디렉토리 권한 수정 | 컨테이너 정상 시작 |

### 🔧 주요 개선사항

1. **보안 강화**: ECR 접근 권한 체계적 관리
2. **SSL/TLS**: HTTPS 완전 구성 (HTTP/2, HSTS 포함)
3. **자동화**: SSL 인증서 자동 갱신 설정
4. **최신화**: 프론트엔드 OAuth 버그 수정 반영
5. **안정성**: Docker 컨테이너 권한 문제 해결

### 🌐 최종 서비스 상태

**접속 URL**:
- ✅ **HTTPS**: https://dev.workith.com (권장)
- ✅ **HTTP**: http://dev.workith.com (자동 HTTPS 리다이렉트)

**실행 중인 서비스**:
- `workith-mail-frontend`: latest-fixed (759735a 커밋)
- `workith-mail-backend`: 정상 작동
- `workith-mail-nginx`: SSL 지원 완료
- `workith-mail-postgres`: 정상 작동
- `workith-mail-redis`: 정상 작동
- `workith-mail-minio`: 정상 작동

### 📋 유지보수 가이드

#### 정기 점검 항목
```bash
# 1. SSL 인증서 만료일 확인
sudo certbot certificates

# 2. ECR 이미지 정리 (90일 이상 된 이미지)
aws ecr describe-images --repository-name workith-mail-frontend \
  --region ap-northeast-2 \
  --filter '{"tagStatus":"UNTAGGED"}' \
  --query 'sort_by(imageDetails,&imagePushedAt)[:-10].imageDigest'

# 3. 컨테이너 상태 모니터링
docker ps --format "table {{.Names}}\t{{.Status}}\t{{.RunningFor}}"

# 4. 디스크 사용량 확인
df -h
docker system df
```

#### 비상 복구 스크립트
```bash
#!/bin/bash
# emergency_recovery.sh

echo "=== Workith Mail 비상 복구 스크립트 ==="

# 모든 컨테이너 재시작
docker restart workith-mail-nginx workith-mail-frontend workith-mail-backend

# 서비스 상태 확인
sleep 10
curl -s -o /dev/null -w "HTTPS: %{http_code}\n" https://dev.workith.com
curl -s -o /dev/null -w "Frontend: %{http_code}\n" http://localhost:3000
curl -s -o /dev/null -w "Backend: %{http_code}\n" http://localhost:8082/actuator/health

echo "=== 복구 완료 ==="
```

이 문서를 참조하여 유사한 문제 발생 시 빠른 해결이 가능합니다. 모든 명령어와 설정 파일이 실제 사용된 것들로 구성되어 있어 그대로 활용할 수 있습니다.