# Docker 기반 메일 시스템 아키텍처 설계서

## 목차
1. [시스템 개요](#1-시스템-개요)
2. [아키텍처 다이어그램](#2-아키텍처-다이어그램)
3. [컨테이너 구성](#3-컨테이너-구성)
4. [네트워크 설계](#4-네트워크-설계)
5. [데이터 저장소 설계](#5-데이터-저장소-설계)
6. [보안 구성](#6-보안-구성)
7. [메일 플로우](#7-메일-플로우)
8. [확장성 및 고가용성](#8-확장성-및-고가용성)
9. [배포 및 운영](#9-배포-및-운영)

## 1. 시스템 개요

### 1.1 목표
- AWS 의존도 최소화 (SES는 Relay Host로만 사용)
- Docker Compose 기반 컨테이너 오케스트레이션
- 10,000 사용자 지원 가능한 확장성
- SSL/TLS 암호화 통신
- 스팸/바이러스 필터링

### 1.2 기술 스택
- **Container Runtime**: Docker 24.x
- **Orchestration**: Docker Compose v3.8
- **Architecture**: ARM64 (t4g.small EC2)
- **Domain**: wrkth.in
- **SSL**: Let's Encrypt

## 2. 아키텍처 다이어그램

```
┌───────────────────────────────────────────────────────────────────┐
│                            Internet                               │
│                    (Users, External Mail Servers)                 │
└─────────────┬──────────────┬──────────────┬──────────────────────┘
              │              │              │
         HTTPS:443      SMTP:25/587    IMAP:993/POP3:995
              │              │              │
┌─────────────▼──────────────▼──────────────▼──────────────────────┐
│                     Nginx (Reverse Proxy + SSL)                   │
│  - SSL Termination (Let's Encrypt)                               │
│  - Load Balancing                                                │
│  - Rate Limiting                                                 │
│  - DDoS Protection                                               │
└─────────────┬──────────────┬──────────────┬──────────────────────┘
              │              │              │
    ┌─────────▼─────┐ ┌─────▼─────┐ ┌──────▼──────┐
    │ Spring Boot  │ │  Postfix  │ │   Dovecot   │
    │  Backend API │ │   (SMTP)  │ │ (IMAP/POP3) │
    └───────┬───────┘ └─────┬─────┘ └──────┬──────┘
            │               │               │
            │       ┌───────▼───────┐       │
            │       │  Mail Filter  │       │
            │       │ (SpamAssassin)│       │
            │       └───────┬───────┘       │
            │               │               │
    ┌───────▼───────────────▼───────────────▼──────┐
    │              Backend Network                 │
    │         (Internal Communication)             │
    └───────┬───────────────┬───────────────┬──────┘
            │               │               │
    ┌───────▼──────┐ ┌─────▼─────┐ ┌──────▼──────┐
    │  PostgreSQL  │ │   Redis   │ │    MinIO    │
    │   Database   │ │   Cache   │ │   Storage   │
    └──────────────┘ └───────────┘ └─────────────┘
                                           │
                                    ┌──────▼──────┐
                                    │   AWS SES   │
                                    │(Relay Host) │
                                    └─────────────┘
```

## 3. 컨테이너 구성

### 3.1 Nginx Container
**역할**: 리버스 프록시, SSL 터미네이션, 로드 밸런싱

```yaml
nginx:
  image: nginx:alpine
  container_name: workith-nginx
  ports:
    - "80:80"      # HTTP (자동 HTTPS 리다이렉트)
    - "443:443"    # HTTPS
    - "25:25"      # SMTP
    - "587:587"    # SMTP Submission
    - "993:993"    # IMAPS
    - "995:995"    # POP3S
  volumes:
    - ./config/nginx/nginx.conf:/etc/nginx/nginx.conf:ro
    - /etc/letsencrypt:/etc/letsencrypt:ro
  networks:
    - frontend_network
    - mail_network
```

**주요 설정**:
- SSL 인증서: `/etc/letsencrypt/live/dev.wrkth.in/`
- 프록시 타임아웃: 300s
- 최대 업로드 크기: 50MB
- Rate limiting: 10r/s per IP

### 3.2 Spring Boot Backend
**역할**: REST API, 비즈니스 로직, 인증/인가

```yaml
backend:
  build:
    context: ./backend
    dockerfile: Dockerfile
  container_name: workith-backend
  environment:
    - SPRING_PROFILES_ACTIVE=aws-dev
    - SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/mail_db
    - MINIO_ENDPOINT=http://minio:9000
    - AWS_SES_REGION=ap-northeast-2
  networks:
    - frontend_network
    - backend_network
    - mail_network
```

**메모리 설정**:
- JVM Heap: 256MB - 1GB
- GC: G1GC
- 리소스 제한: 1.2GB RAM, 1 CPU

### 3.3 Postfix SMTP Server
**역할**: 메일 송신, AWS SES 릴레이

```yaml
postfix:
  build:
    context: ./docker/postfix
    dockerfile: Dockerfile
  container_name: workith-postfix
  hostname: mail.wrkth.in
  environment:
    - MAIL_DOMAIN=wrkth.in
    - RELAY_HOST=[email-smtp.ap-northeast-2.amazonaws.com]:587
  networks:
    - mail_network
    - backend_network
```

**주요 기능**:
- DKIM 서명
- SPF 검증
- TLS 암호화
- AWS SES 릴레이

### 3.4 Dovecot IMAP/POP3 Server
**역할**: 메일 수신, 메일박스 관리

```yaml
dovecot:
  build:
    context: ./docker/dovecot
    dockerfile: Dockerfile
  container_name: workith-dovecot
  hostname: mail.wrkth.in
  environment:
    - MAIL_DOMAIN=wrkth.in
    - MAILBOX_FORMAT=maildir
  networks:
    - mail_network
    - backend_network
```

**주요 기능**:
- Maildir 형식 저장
- SSL/TLS 지원
- 사용자당 1GB 쿼터
- PostgreSQL 인증 연동

### 3.5 Mail Filter (SpamAssassin + ClamAV)
**역할**: 스팸 및 바이러스 필터링

```yaml
mail-filter:
  build:
    context: ./docker/mail-filter
    dockerfile: Dockerfile
  container_name: workith-mail-filter
  ports:
    - "10025:10025"
  environment:
    - SPAM_THRESHOLD=5.0
    - VIRUS_SCANNING=true
  networks:
    - mail_network
```

**필터링 규칙**:
- 스팸 점수 임계값: 5.0
- 바이러스 스캔: 활성화
- 베이지안 학습: 활성화
- 차단 목록: RBL 체크

### 3.6 PostgreSQL Database
**역할**: 메타데이터, 사용자 정보, 메일 인덱스

```yaml
postgres:
  image: postgres:15-alpine
  container_name: workith-postgres
  environment:
    - POSTGRES_DB=mail_db
    - POSTGRES_SHARED_BUFFERS=128MB
  volumes:
    - postgres_data:/var/lib/postgresql/data
  networks:
    - backend_network
```

**최적화 설정**:
- Shared Buffers: 128MB
- Effective Cache: 512MB
- 연결 풀: 100

### 3.7 Redis Cache
**역할**: 세션 관리, 캐싱, 임시 데이터

```yaml
redis:
  image: redis:7-alpine
  container_name: workith-redis
  command: redis-server --maxmemory 256mb --maxmemory-policy allkeys-lru
  networks:
    - backend_network
```

**캐시 전략**:
- 최대 메모리: 256MB
- Eviction: LRU
- 영속성: AOF

### 3.8 MinIO Object Storage
**역할**: 파일 첨부, 대용량 파일 저장

```yaml
minio:
  image: minio/minio:latest
  container_name: workith-minio
  command: server /data{1...4} --console-address ":9001"
  environment:
    - MINIO_DISTRIBUTED_MODE=true
  volumes:
    - minio_data1:/data1
    - minio_data2:/data2
    - minio_data3:/data3
    - minio_data4:/data4
  networks:
    - backend_network
```

**고가용성 구성**:
- 4노드 분산 모드
- Erasure Coding
- 자동 복구

## 4. 네트워크 설계

### 4.1 네트워크 세그멘테이션

```yaml
networks:
  frontend_network:
    driver: bridge
    ipam:
      config:
        - subnet: 172.20.0.0/24
    driver_opts:
      com.docker.network.bridge.name: frontend-br
  
  backend_network:
    driver: bridge
    ipam:
      config:
        - subnet: 172.21.0.0/24
    driver_opts:
      com.docker.network.bridge.name: backend-br
  
  mail_network:
    driver: bridge
    ipam:
      config:
        - subnet: 172.22.0.0/24
    driver_opts:
      com.docker.network.bridge.name: mail-br
```

### 4.2 네트워크 정책

| 네트워크 | 용도 | 접근 가능 서비스 |
|---------|------|-----------------|
| frontend_network | 웹 트래픽 | Nginx ↔ Backend |
| backend_network | 데이터 접근 | Backend ↔ DB/Cache/Storage |
| mail_network | 메일 트래픽 | Mail servers ↔ Backend |

### 4.3 방화벽 규칙

```bash
# Inbound Rules
- 80/tcp   : HTTP (리다이렉트)
- 443/tcp  : HTTPS
- 25/tcp   : SMTP
- 587/tcp  : Submission
- 993/tcp  : IMAPS
- 995/tcp  : POP3S

# Outbound Rules
- 25/tcp   : SMTP (차단, SES 릴레이 사용)
- 587/tcp  : AWS SES
- 443/tcp  : HTTPS
```

## 5. 데이터 저장소 설계

### 5.1 볼륨 매핑

```yaml
volumes:
  # 애플리케이션 데이터
  postgres_data:     # 데이터베이스
  redis_data:        # 캐시
  minio_data[1-4]:   # 객체 저장소
  
  # 메일 데이터
  mail_data:         # 메일박스
  postfix_spool:     # 큐
  
  # 로그
  app_logs:          # 애플리케이션
  mail_logs:         # 메일 서버
```

### 5.2 백업 전략

- **PostgreSQL**: 일일 덤프, 7일 보관
- **MinIO**: 크로스-리전 복제
- **메일 데이터**: 증분 백업, 30일 보관

### 5.3 데이터 보존 정책

| 데이터 타입 | 보존 기간 | 백업 주기 |
|------------|----------|----------|
| 메일 본문 | 90일 | 일일 |
| 첨부 파일 | 30일 | 주간 |
| 로그 | 30일 | 실시간 |
| 세션 | 24시간 | N/A |

## 6. 보안 구성

### 6.1 SSL/TLS 설정

```nginx
# Nginx SSL 설정
ssl_certificate /etc/letsencrypt/live/dev.wrkth.in/fullchain.pem;
ssl_certificate_key /etc/letsencrypt/live/dev.wrkth.in/privkey.pem;
ssl_protocols TLSv1.2 TLSv1.3;
ssl_ciphers HIGH:!aNULL:!MD5;
ssl_prefer_server_ciphers on;
```

### 6.2 메일 보안

- **SPF 레코드**: `v=spf1 include:amazonses.com ~all`
- **DKIM**: 2048비트 RSA 키
- **DMARC**: `v=DMARC1; p=quarantine; rua=mailto:dmarc@wrkth.in`

### 6.3 접근 제어

```yaml
# Docker 시크릿 관리
secrets:
  db_password:
    external: true
  redis_password:
    external: true
  minio_secret:
    external: true
  ses_credentials:
    external: true
```

### 6.4 보안 헤더

```nginx
# Security Headers
add_header X-Frame-Options "SAMEORIGIN";
add_header X-Content-Type-Options "nosniff";
add_header X-XSS-Protection "1; mode=block";
add_header Strict-Transport-Security "max-age=31536000; includeSubDomains";
```

## 7. 메일 플로우

### 7.1 인바운드 메일

```
External Sender → MX Record (mail.wrkth.in)
    → Nginx (Port 25/587)
    → Postfix (SMTP)
    → Mail Filter (스팸/바이러스 체크)
    → Dovecot (메일박스 저장)
    → PostgreSQL (메타데이터)
    → MinIO (첨부파일)
```

### 7.2 아웃바운드 메일

```
Spring Boot API → Postfix (내부 SMTP)
    → AWS SES (Relay Host)
    → External Recipient
```

### 7.3 메일 조회

```
Client → Nginx (HTTPS)
    → Spring Boot API
    → Redis (캐시 체크)
    → PostgreSQL (메타데이터)
    → Dovecot (메일 본문)
    → MinIO (첨부파일)
```

## 8. 확장성 및 고가용성

### 8.1 수평 확장 전략

```yaml
# Docker Swarm Mode (Phase 2)
services:
  backend:
    deploy:
      replicas: 3
      update_config:
        parallelism: 1
        delay: 10s
      restart_policy:
        condition: on-failure
```

### 8.2 로드 밸런싱

```nginx
upstream backend_cluster {
    least_conn;
    server backend1:8080 weight=1;
    server backend2:8080 weight=1;
    server backend3:8080 weight=1;
}
```

### 8.3 페일오버

- **Primary-Secondary** DB 복제
- **Redis Sentinel** 모니터링
- **MinIO** 자동 힐링

### 8.4 성능 지표

| 지표 | 목표값 | 현재값 |
|-----|--------|--------|
| 동시 접속자 | 1,000 | 500 |
| 메일 처리량 | 100/초 | 50/초 |
| API 응답시간 | <200ms | 150ms |
| 가용성 | 99.9% | 99.5% |

## 9. 배포 및 운영

### 9.1 배포 프로세스

```bash
#!/bin/bash
# 배포 스크립트

# 1. 환경 변수 로드
source .env.aws-dev

# 2. 이미지 빌드
docker-compose -f docker-compose.aws-dev.yml build

# 3. 헬스체크
docker-compose -f docker-compose.aws-dev.yml ps

# 4. 롤링 업데이트
docker-compose -f docker-compose.aws-dev.yml up -d --no-deps --build backend

# 5. 검증
curl -f https://dev.wrkth.in/health || exit 1
```

### 9.2 모니터링

```yaml
# Prometheus + Grafana (Phase 2)
monitoring:
  prometheus:
    ports:
      - "9090:9090"
  grafana:
    ports:
      - "3000:3000"
```

**모니터링 지표**:
- Container CPU/Memory
- Network I/O
- Disk Usage
- Mail Queue Size
- API Response Time
- Error Rate

### 9.3 로깅

```yaml
logging:
  driver: json-file
  options:
    max-size: "10m"
    max-file: "3"
    labels: "service,environment"
```

**로그 수집**:
- Application Logs → ELK Stack
- Mail Logs → Syslog
- Access Logs → CloudWatch

### 9.4 유지보수

**일일 작업**:
- 로그 점검
- 큐 모니터링
- 백업 확인

**주간 작업**:
- 보안 패치
- 성능 분석
- 용량 계획

**월간 작업**:
- SSL 인증서 갱신
- 취약점 스캔
- DR 테스트

### 9.5 트러블슈팅

**일반적인 이슈**:

1. **메일 전송 실패**
   ```bash
   docker exec workith-postfix postqueue -p
   docker logs workith-postfix --tail 100
   ```

2. **높은 메모리 사용**
   ```bash
   docker stats
   docker-compose restart backend
   ```

3. **SSL 인증서 갱신**
   ```bash
   certbot renew --nginx
   docker-compose restart nginx
   ```

## 10. 비용 최적화

### 10.1 리소스 할당

| 서비스 | CPU | Memory | 비고 |
|--------|-----|--------|------|
| Nginx | 0.2 | 128MB | 정적 |
| Backend | 1.0 | 1.2GB | 동적 |
| PostgreSQL | 0.5 | 512MB | 고정 |
| Redis | 0.3 | 256MB | 캐시 |
| MinIO | 0.4 | 512MB | I/O |
| Postfix | 0.3 | 256MB | 큐 |
| Dovecot | 0.3 | 256MB | 저장 |
| Mail Filter | 0.4 | 512MB | CPU |

### 10.2 예상 비용 (월간)

- **EC2 t4g.small**: $12
- **EBS Storage**: $5
- **Data Transfer**: $3
- **AWS SES**: $10 (100K 이메일)
- **Total**: ~$30/월

## 11. 마이그레이션 계획

### Phase 1: MVP (현재)
- 기본 메일 송수신
- OAuth 인증
- 파일 첨부

### Phase 2: 확장
- Kubernetes 마이그레이션
- 다중 노드 클러스터
- 고급 보안 기능

### Phase 3: Enterprise
- SAML SSO
- DRM 통합
- 규정 준수 (GDPR, HIPAA)

## 12. 참고 자료

- [Docker Compose Reference](https://docs.docker.com/compose/)
- [Postfix Configuration](http://www.postfix.org/documentation.html)
- [Dovecot Wiki](https://doc.dovecot.org/)
- [AWS SES Developer Guide](https://docs.aws.amazon.com/ses/)
- [Let's Encrypt Documentation](https://letsencrypt.org/docs/)

---

**작성일**: 2024-01-XX
**버전**: 1.0
**작성자**: System Architect Team
**검토자**: DevOps Team