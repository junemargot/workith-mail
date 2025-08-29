# AWS Docker 기반 메일 시스템 배포 가이드

## 📋 목차
1. [개요](#개요)
2. [시스템 아키텍처](#시스템-아키텍처)
3. [도메인 설정](#도메인-설정)
4. [Docker 구성](#docker-구성)
5. [ECR 기반 배포 절차](#ecr-기반-배포-절차)
6. [운영 가이드](#운영-가이드)
7. [트러블슈팅](#트러블슈팅)

---

## 개요

### 프로젝트 정보
- **프로젝트명**: Workith Mail
- **도메인**: wrkth.in (기존 workith.com에서 변경)
- **환경**: AWS EC2 개발 서버
- **인스턴스**: t4g.small (ARM64)
- **IP**: 43.200.102.221

### 주요 특징
- ✅ AWS 서비스 의존도 최소화 (SES는 릴레이로만 사용)
- ✅ Docker Compose 기반 컨테이너 오케스트레이션
- ✅ **ECR 기반 이미지 관리** (로컬 빌드 → ECR 푸시 → EC2 풀)
- ✅ Postfix/Dovecot을 통한 직접 메일 송수신
- ✅ SpamAssassin/ClamAV 통합 필터링
- ✅ Let's Encrypt SSL 인증서
- ✅ 자동화된 배포 스크립트
- ✅ **EC2 리소스 최적화** (빌드 작업을 로컬로 이동)

---

## 시스템 아키텍처

### 전체 구조
```
┌──────────────────────────────────────────────────────────┐
│                     Developer Machine                      │
│  • 코드 개발                                               │
│  • Docker 이미지 빌드                                      │
│  • ECR로 이미지 푸시                                       │
└──────────────────────┬───────────────────────────────────┘
                       │
                       ▼
┌──────────────────────────────────────────────────────────┐
│                    Amazon ECR                              │
│  • workith-mail-backend                                    │
│  • workith-mail-postfix                                    │
│  • workith-mail-dovecot                                    │
│  • workith-mail-mail-filter                                │
└──────────────────────┬───────────────────────────────────┘
                       │ Pull Images
                       ▼
┌──────────────────────────────────────────────────────────┐
│                  EC2 Instance (AWS)                        │
│                  43.200.102.221                            │
│  • 이미지 Pull만 수행 (빌드 X)                            │
│  • Docker Compose로 컨테이너 실행                          │
└──────────────────────┬───────────────────────────────────┘
                       │
        ┌──────────────┼──────────────────────┐
        │        Docker Networks               │
        ├──────────┬──────────┬────────────────┤
        │          │          │                │
┌───────▼────────┐ ┌──▼────┐ ┌──▼──────────┐ ┌──▼────────┐
│Frontend Network│ │Backend│ │Mail Network │ │AWS SES    │
│  172.20.0.0/24 │ │Network│ │172.22.0.0/24│ │(Relay)    │
│ • Nginx        │ │172.21.│ │• Postfix    │ └───────────┘
│ • MailHog UI   │ │0.0/24 │ │• Dovecot    │
└────────────────┘ │       │ │• Filter     │
                   │• Spring│ └─────────────┘
                   │• Postgres
                   │• Redis  │
                   │• MinIO  │
                   └─────────┘
```

### 컨테이너 구성

| 컨테이너 | 용도 | 포트 | 메모리 | CPU |
|---------|------|------|--------|-----|
| Nginx | 리버스 프록시, SSL | 80, 443 | 256M | 0.3 |
| Backend | Spring Boot API | 8082 | 1024M | 0.8 |
| PostgreSQL | 데이터베이스 | 5432 | 512M | 0.5 |
| Redis | 캐시/세션 | 6379 | 256M | 0.2 |
| MinIO | 파일 스토리지 | 9000, 9001 | 256M | 0.3 |
| Postfix | SMTP 서버 | 25, 587, 465 | 256M | 0.3 |
| Dovecot | IMAP/POP3 | 110, 143, 993, 995 | 256M | 0.3 |
| Mail Filter | 스팸/바이러스 필터 | 10025, 10026 | 512M | 0.4 |
| MailHog | 개발용 메일 캐처 | 1025, 8025 | 128M | 0.1 |

### 네트워크 구성

```yaml
networks:
  frontend_network: 172.20.0.0/24  # 웹 트래픽
  backend_network: 172.21.0.0/24   # 데이터 접근
  mail_network: 172.22.0.0/24      # 메일 트래픽
```

---

## 도메인 설정

### 1. DNS 레코드 (Route53)

#### A 레코드
```
wrkth.in        → 43.200.102.221
dev.wrkth.in    → 43.200.102.221
www.wrkth.in    → 43.200.102.221
mail.wrkth.in   → 43.200.102.221
```

#### MX 레코드
```
wrkth.in  10  inbound-smtp.ap-northeast-2.amazonaws.com
```

#### TXT 레코드
```
# SPF
wrkth.in  "v=spf1 include:amazonses.com ~all"

# DMARC
_dmarc.wrkth.in  "v=DMARC1; p=quarantine; rua=mailto:admin@wrkth.in; ruf=mailto:admin@wrkth.in"

# SES 검증
_amazonses.wrkth.in  "wkV3oaDap91vY04Q+Glsym3tGo6laLOiZx3Lims4iBA="
```

#### CNAME 레코드 (DKIM)
```
ojf577rjfdp6hqhefvrequkr6f76axed._domainkey.wrkth.in → ojf577rjfdp6hqhefvrequkr6f76axed.dkim.amazonses.com
uq3coohojzb4orxqqetkmasyloqm63io._domainkey.wrkth.in → uq3coohojzb4orxqqetkmasyloqm63io.dkim.amazonses.com
tfhrfr7af55izaunjhql4ekdamzy3dho._domainkey.wrkth.in → tfhrfr7af55izaunjhql4ekdamzy3dho.dkim.amazonses.com
```

### 2. SSL 인증서 (Let's Encrypt)

#### 발급된 인증서
- 도메인: dev.wrkth.in, wrkth.in, www.wrkth.in, mail.wrkth.in
- 위치: `/etc/letsencrypt/live/dev.wrkth.in/`
- 만료일: 인증서 발급일로부터 90일
- 자동 갱신: Certbot cron job 설정됨

---

## Docker 구성

### 1. 주요 파일 구조
```
workith-mail/
├── docker-compose.aws-dev.yml    # AWS 개발용 Docker Compose
├── .env.aws-dev                  # 환경변수 파일
├── backend/
│   └── Dockerfile                # Spring Boot 백엔드 이미지
├── config/
│   ├── nginx/
│   │   ├── nginx.conf            # Nginx 기본 설정
│   │   └── conf.d/
│   │       └── dev.wrkth.in.conf # 도메인별 설정
│   ├── postfix/
│   │   └── main.cf               # Postfix 설정
│   └── dovecot/
│       └── dovecot.conf          # Dovecot 설정
├── docker/
│   ├── postfix/
│   │   ├── Dockerfile.aws        # Postfix 이미지
│   │   └── docker-entrypoint.sh  # 시작 스크립트
│   ├── dovecot/
│   │   └── Dockerfile.aws        # Dovecot 이미지
│   └── mail-filter/
│       └── Dockerfile            # 메일 필터 이미지
└── scripts/
    ├── setup-ecr-repositories.sh # ECR 레포지토리 설정
    ├── build-and-push-ecr.sh     # 로컬 빌드 및 ECR 푸시
    └── deploy-aws-dev.sh         # EC2 배포 (Pull 전용)
```

### 2. docker-compose.aws-dev.yml 주요 설정

```yaml
version: '3.8'

services:
  nginx:
    image: nginx:alpine
    ports:
      - "80:80"
      - "443:443"
    volumes:
      - /etc/letsencrypt:/etc/letsencrypt:ro  # SSL 인증서
      - ./config/nginx:/etc/nginx:ro          # Nginx 설정
    networks:
      - frontend_network
      - backend_network

  backend:
    image: ${ECR_REPOSITORY_URL}${PROJECT_NAME}-backend:latest
    environment:
      SPRING_PROFILES_ACTIVE: aws-dev
      DB_HOST: postgres
      REDIS_HOST: redis
      MAIL_HOST: postfix
    networks:
      - backend_network
      - mail_network

  postfix:
    image: ${ECR_REPOSITORY_URL}${PROJECT_NAME}-postfix:latest
    environment:
      RELAY_HOST: email-smtp.ap-northeast-2.amazonaws.com
      AWS_ACCESS_KEY_ID: ${AWS_ACCESS_KEY_ID}
      AWS_SECRET_ACCESS_KEY: ${AWS_SECRET_ACCESS_KEY}
    networks:
      - mail_network

  dovecot:
    image: ${ECR_REPOSITORY_URL}${PROJECT_NAME}-dovecot:latest
    # ...

  mail-filter:
    image: ${ECR_REPOSITORY_URL}${PROJECT_NAME}-mail-filter:latest
    # ...
```

### 3. 환경변수 파일 (.env.aws-dev)

```bash
# 기본 설정
PROJECT_NAME=workith-mail
DOMAIN_NAME=wrkth.in
SUBDOMAIN=dev

# ECR 설정 (중요!)
ECR_REPOSITORY_URL=935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/

# 데이터베이스
DB_HOST=postgres
DB_NAME=mail_db
DB_USER=mail_user
DB_PASSWORD=<secure_password>

# Redis
REDIS_HOST=redis
REDIS_PASSWORD=<secure_password>

# AWS SES
AWS_REGION=ap-northeast-2
AWS_ACCESS_KEY_ID=<your_access_key>
AWS_SECRET_ACCESS_KEY=<your_secret_key>
AWS_SES_ENABLED=true

# SSL
SSL_CERT_DOMAIN=dev.wrkth.in
```

---

## ECR 기반 배포 절차

### 1. 배포 아키텍처 개요

**개선된 배포 워크플로우:**
```
[로컬 개발] → [로컬 빌드] → [ECR 푸시] → [EC2 Pull] → [실행]
```

**주요 개선사항:**
- ✅ EC2 서버에서 빌드 작업 제거
- ✅ 로컬 머신에서 모든 빌드 수행
- ✅ ECR을 중앙 이미지 저장소로 활용
- ✅ EC2는 이미지 Pull 및 실행만 담당
- ✅ t4g.small 인스턴스 리소스 절약

### 2. 사전 준비

#### 필수 요구사항
- **로컬 환경:**
  - Docker Desktop 설치
  - AWS CLI 설치 및 구성
  - 충분한 디스크 공간 (최소 10GB)
- **AWS 환경:**
  - EC2 인스턴스 (t4g.small)
  - ECR 접근 권한
  - SSH 키 (`~/.ssh/workith-mail-dev.pem`)

#### AWS CLI 구성
```bash
# AWS 자격 증명 설정
aws configure
# AWS Access Key ID: <your_key>
# AWS Secret Access Key: <your_secret>
# Default region: ap-northeast-2
# Default output format: json

# 구성 확인
aws sts get-caller-identity
```

### 3. ECR 레포지토리 설정 (최초 1회)

```bash
# ECR 레포지토리 생성 및 설정
./scripts/setup-ecr-repositories.sh
```

이 스크립트가 수행하는 작업:
- 4개의 ECR 레포지토리 생성
  - workith-mail-backend
  - workith-mail-postfix
  - workith-mail-dovecot
  - workith-mail-mail-filter
- 수명 주기 정책 설정 (오래된 이미지 자동 삭제)
- 이미지 스캔 활성화

### 4. 로컬 빌드 및 ECR 푸시

```bash
# Docker 이미지 빌드 및 ECR로 푸시
./scripts/build-and-push-ecr.sh
```

스크립트 실행 과정:
1. **ECR 로그인**
2. **백엔드 JAR 빌드** (Spring Boot)
3. **Docker 이미지 빌드**
   - backend: Spring Boot 애플리케이션
   - postfix: SMTP 서버
   - dovecot: IMAP/POP3 서버
   - mail-filter: 스팸/바이러스 필터
4. **ECR로 이미지 푸시**
   - latest 태그
   - 타임스탬프 태그 (버전 관리용)

### 5. EC2 서버 배포

```bash
# EC2 서버에 배포 (Pull만 수행)
./scripts/deploy-aws-dev.sh
```

스크립트가 자동으로 수행하는 작업:
1. **사전 확인**
   - SSH 연결 테스트
   - 환경변수 파일 확인
2. **설정 파일 전송** (Docker 파일 제외)
3. **ECR에서 이미지 Pull**
4. **Docker Compose 실행**
5. **헬스체크 및 모니터링**

### 6. 수동 배포 (대안)

수동으로 배포하려면:

#### Step 1: 로컬에서 이미지 빌드
```bash
# ECR 로그인
aws ecr get-login-password --region ap-northeast-2 | \
docker login --username AWS --password-stdin \
935827529759.dkr.ecr.ap-northeast-2.amazonaws.com

# 이미지 빌드
docker build -t 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-backend:latest ./backend
docker build -t 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-postfix:latest -f ./docker/postfix/Dockerfile.aws .
docker build -t 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-dovecot:latest -f ./docker/dovecot/Dockerfile.aws .
docker build -t 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-mail-filter:latest -f ./docker/mail-filter/Dockerfile .

# ECR로 푸시
docker push 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-backend:latest
docker push 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-postfix:latest
docker push 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-dovecot:latest
docker push 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-mail-filter:latest
```

#### Step 2: EC2에서 배포
```bash
# EC2 접속
ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@43.200.102.221

# ECR 로그인
aws ecr get-login-password --region ap-northeast-2 | \
docker login --username AWS --password-stdin \
935827529759.dkr.ecr.ap-northeast-2.amazonaws.com

# 이미지 Pull
docker pull 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-backend:latest
docker pull 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-postfix:latest
docker pull 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-dovecot:latest
docker pull 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-mail-filter:latest

# Docker Compose 실행
cd ~/workith-mail
docker-compose -f docker-compose.aws-dev.yml up -d
```

### 7. 배포 확인

#### 서비스 상태 확인
```bash
docker-compose -f docker-compose.aws-dev.yml ps
```

#### 헬스체크
```bash
# Backend API
curl https://dev.wrkth.in/actuator/health

# Nginx
curl -I https://dev.wrkth.in

# MailHog UI
curl https://mail.wrkth.in
```

---

## 운영 가이드

### 1. 배포 워크플로우

#### 일반적인 배포 프로세스
```bash
# 1. 코드 수정 후 커밋
git add .
git commit -m "feat: new feature"
git push

# 2. 로컬에서 이미지 빌드 및 ECR 푸시
./scripts/build-and-push-ecr.sh

# 3. EC2 서버에 배포
./scripts/deploy-aws-dev.sh
```

#### 빠른 배포 (특정 서비스만)
```bash
# 백엔드만 빌드하고 배포
cd backend && ./gradlew build
docker build -t 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-backend:latest .
docker push 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-backend:latest

# EC2에서 백엔드만 재시작
ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@43.200.102.221 << EOF
  cd ~/workith-mail
  docker pull 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-backend:latest
  docker-compose -f docker-compose.aws-dev.yml up -d backend
EOF
```

### 2. ECR 이미지 관리

#### 이미지 목록 확인
```bash
# 특정 레포지토리의 이미지 확인
aws ecr list-images \
    --repository-name workith-mail-backend \
    --region ap-northeast-2 \
    --query 'imageIds[*].imageTag' \
    --output table
```

#### 오래된 이미지 삭제
```bash
# 특정 태그 삭제
aws ecr batch-delete-image \
    --repository-name workith-mail-backend \
    --image-ids imageTag=old-tag \
    --region ap-northeast-2
```

### 3. 컨테이너 관리

#### 컨테이너 시작/중지
```bash
# 전체 시작
docker-compose -f docker-compose.aws-dev.yml up -d

# 전체 중지
docker-compose -f docker-compose.aws-dev.yml down

# 특정 서비스만 재시작
docker-compose -f docker-compose.aws-dev.yml restart backend
```

#### 로그 확인
```bash
# 전체 로그
docker-compose -f docker-compose.aws-dev.yml logs -f

# 특정 서비스 로그
docker-compose -f docker-compose.aws-dev.yml logs -f backend
docker-compose -f docker-compose.aws-dev.yml logs -f postfix
```

### 2. 백업 및 복구

#### 데이터베이스 백업
```bash
# PostgreSQL 백업
docker exec workith-mail-postgres \
    pg_dump -U mail_user mail_db > backup_$(date +%Y%m%d).sql

# 백업 파일 S3 업로드
aws s3 cp backup_*.sql s3://workith-mail-backups/
```

#### 볼륨 백업
```bash
# Docker 볼륨 백업
docker run --rm \
    -v workith-mail_postgres_data:/data \
    -v $(pwd):/backup \
    alpine tar czf /backup/postgres_data_$(date +%Y%m%d).tar.gz /data
```

### 3. SSL 인증서 관리

#### 인증서 갱신
```bash
# 수동 갱신
sudo certbot renew

# 갱신 후 Nginx 재시작
docker-compose -f docker-compose.aws-dev.yml restart nginx
```

#### 자동 갱신 확인
```bash
# Cron job 확인
sudo crontab -l | grep certbot
# 출력: 0 0,12 * * * certbot renew --quiet --post-hook 'systemctl reload nginx'
```

### 4. 모니터링

#### 리소스 사용량 확인
```bash
# Docker 리소스 사용량 (배포 후 확인 권장)
docker stats --no-stream --format "table {{.Name}}\t{{.CPUPerc}}\t{{.MemUsage}}\t{{.MemPerc}}"

# ECR 스토리지 사용량
aws ecr describe-repository-statistics \
    --repository-name workith-mail-backend \
    --region ap-northeast-2

# 시스템 리소스
htop
```

#### 메일 큐 확인
```bash
# Postfix 메일 큐
docker exec workith-mail-postfix postqueue -p

# 큐 비우기
docker exec workith-mail-postfix postsuper -d ALL
```

### 5. 메일 테스트

#### 발송 테스트
```bash
# AWS SES를 통한 발송 테스트
aws ses send-email \
    --from noreply@wrkth.in \
    --to test@example.com \
    --subject "Test Email" \
    --text "Test message from wrkth.in" \
    --region ap-northeast-2
```

#### 수신 테스트
```bash
# Telnet으로 SMTP 테스트
telnet mail.wrkth.in 25
HELO test
MAIL FROM: test@external.com
RCPT TO: user@wrkth.in
DATA
Subject: Test
Test message
.
QUIT
```

---

## 트러블슈팅

### 1. 일반적인 문제

#### 포트 충돌
```bash
# 문제: Address already in use
# 해결: 사용 중인 포트 확인
sudo netstat -tulpn | grep :80
# Docker 컨테이너 중지
docker stop <container_name>
```

#### 메모리 부족
```bash
# 문제: Cannot allocate memory
# 해결: 불필요한 컨테이너 정리
docker system prune -a
# 메모리 제한 조정 (docker-compose.yml)
deploy:
  resources:
    limits:
      memory: 256M  # 줄이기
```

### 2. 메일 관련 문제

#### SES 릴레이 실패
```bash
# 증상: Authentication failed
# 확인사항:
# 1. AWS 자격 증명 확인
docker exec workith-mail-postfix \
    cat /etc/postfix/sasl/sasl_passwd

# 2. SES 샌드박스 상태 확인
aws ses get-send-quota --region ap-northeast-2

# 3. 도메인 검증 상태
aws ses get-identity-verification-attributes \
    --identities wrkth.in --region ap-northeast-2
```

#### 메일 수신 안됨
```bash
# 1. MX 레코드 확인
dig MX wrkth.in

# 2. Postfix 로그 확인
docker logs workith-mail-postfix --tail 100

# 3. Dovecot 상태 확인
docker exec workith-mail-dovecot doveadm user '*'
```

### 3. SSL 인증서 문제

#### 인증서 만료
```bash
# 인증서 상태 확인
sudo certbot certificates

# 강제 갱신
sudo certbot renew --force-renewal

# Nginx 재시작
docker-compose -f docker-compose.aws-dev.yml restart nginx
```

### 4. 데이터베이스 연결 문제

#### PostgreSQL 연결 실패
```bash
# 1. 컨테이너 상태 확인
docker ps | grep postgres

# 2. 연결 테스트
docker exec -it workith-mail-postgres \
    psql -U mail_user -d mail_db -c "SELECT 1"

# 3. 네트워크 확인
docker network ls
docker network inspect workith-mail_backend_network
```

### 5. 디버깅 명령어

#### 컨테이너 내부 접속
```bash
# Bash shell 접속
docker exec -it workith-mail-backend /bin/bash
docker exec -it workith-mail-postfix /bin/sh
```

#### 환경변수 확인
```bash
docker exec workith-mail-backend env | grep MAIL
```

#### 네트워크 테스트
```bash
# 컨테이너 간 통신 테스트
docker exec workith-mail-backend ping postgres
docker exec workith-mail-backend nc -zv postfix 587
```

---

## 부록

### A. 유용한 스크립트

#### 전체 시스템 재시작
```bash
#!/bin/bash
cd ~/workith-mail
docker-compose -f docker-compose.aws-dev.yml down
docker system prune -f

# ECR에서 최신 이미지 Pull
docker pull 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-backend:latest
docker pull 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-postfix:latest
docker pull 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-dovecot:latest
docker pull 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-mail-filter:latest

docker-compose -f docker-compose.aws-dev.yml up -d
```

#### ECR 이미지 태그 관리
```bash
#!/bin/bash
# 특정 버전으로 태그
VERSION="v1.0.0"
for SERVICE in backend postfix dovecot mail-filter; do
    docker tag 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-${SERVICE}:latest \
               935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-${SERVICE}:${VERSION}
    docker push 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-${SERVICE}:${VERSION}
done
```

#### 로그 수집
```bash
#!/bin/bash
LOG_DIR="logs_$(date +%Y%m%d_%H%M%S)"
mkdir -p $LOG_DIR
for service in $(docker-compose ps --services); do
    docker-compose logs --no-color $service > $LOG_DIR/${service}.log
done
tar czf ${LOG_DIR}.tar.gz $LOG_DIR
```

### B. 성능 최적화 팁

#### 빌드 시간 단축
- Docker 레이어 캐싱 활용
- 멀티 스테이지 빌드 사용
- `.dockerignore` 파일로 불필요한 파일 제외

#### ECR 비용 절감
- 수명 주기 정책으로 오래된 이미지 자동 삭제
- 태그되지 않은 이미지 1일 후 삭제
- 최대 10개 이미지만 보관

#### EC2 리소스 절약
- 빌드 작업을 로컬로 이동
- 컨테이너 메모리 제한 설정
- 불필요한 컨테이너 정기 정리

### C. 참고 링크

- [AWS ECR 문서](https://docs.aws.amazon.com/ecr/)
- [AWS SES 설정 가이드](https://docs.aws.amazon.com/ses/)
- [Docker Compose 문서](https://docs.docker.com/compose/)
- [Postfix 설정 매뉴얼](http://www.postfix.org/documentation.html)
- [Dovecot 위키](https://wiki.dovecot.org/)
- [Let's Encrypt 문서](https://letsencrypt.org/docs/)

### D. 연락처

- **프로젝트 관리자**: admin@wrkth.in
- **기술 지원**: support@wrkth.in
- **긴급 연락처**: AWS Support Console

---

*최종 업데이트: 2025년 8월 28일*
*버전: 2.0.0*
*주요 변경: ECR 기반 배포 시스템으로 개선*