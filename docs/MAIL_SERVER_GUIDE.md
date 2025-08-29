# Workith Mail Server 완전 구현 가이드

이 문서는 Postfix/Dovecot 기반의 완전한 메일 서버 시스템 구현에 대한 종합적인 가이드입니다.

## 📋 목차

- [시스템 아키텍처](#-시스템-아키텍처)
- [구성 요소](#-구성-요소)
- [설치 및 설정](#-설치-및-설정)
- [사용법](#-사용법)
- [모니터링 및 관리](#-모니터링-및-관리)
- [보안 설정](#-보안-설정)
- [문제해결](#-문제해결)

## 🏗 시스템 아키텍처

```mermaid
graph TB
    Client[메일 클라이언트] --> Frontend[React 웹 클라이언트]
    Client --> SMTP[Postfix SMTP:587]
    Client --> IMAP[Dovecot IMAP:143]
    
    Frontend --> SpringBoot[Spring Boot API:8080]
    SpringBoot --> PostgreSQL[(PostgreSQL)]
    SpringBoot --> Redis[(Redis)]
    SpringBoot --> MinIO[(MinIO)]
    
    SMTP --> Rspamd[Rspamd 스팸필터]
    SMTP --> OpenDKIM[OpenDKIM 서명]
    Rspamd --> ClamAV[ClamAV 바이러스 스캔]
    
    SMTP --> Dovecot[Dovecot LMTP:24]
    Dovecot --> MailStorage[Mail Storage]
    
    SpringBoot --> SMTP
    SpringBoot --> IMAP
    
    Monitor[Prometheus] --> Grafana[Grafana 대시보드]
    Loki[Loki] --> Grafana
    Promtail --> Loki
```

## 🔧 구성 요소

### 메일 서버 핵심 구성 요소

1. **Postfix (MTA)** - 메일 전송 에이전트
   - SMTP 서버 (포트 25, 587, 465)
   - 메일 라우팅 및 큐 관리
   - PostgreSQL과 연동하여 가상 사용자 관리

2. **Dovecot (MDA)** - 메일 배달 에이전트  
   - IMAP/POP3 서버 (포트 143, 993, 110, 995)
   - LMTP를 통한 메일 배달
   - Sieve 메일 필터링 지원

3. **Rspamd** - 통합 스팸 필터링 시스템
   - 베이지안 필터링
   - DKIM, SPF, DMARC 검증
   - 신경망 기반 학습
   - 웹 관리 인터페이스

4. **ClamAV** - 바이러스 스캐닝
   - 실시간 바이러스 검사
   - 자동 패턴 업데이트

5. **OpenDKIM** - DKIM 서명 및 검증
   - 자동 키 생성
   - 도메인별 DKIM 설정

### 데이터 저장소

6. **PostgreSQL** - 가상 사용자 데이터베이스
   - 사용자 계정 관리
   - 도메인 설정
   - 별칭 관리
   - 메일 통계

7. **Redis** - 세션 및 캐시
   - 사용자 세션 관리
   - Rspamd 데이터 저장
   - 성능 향상을 위한 캐싱

8. **MinIO** - 첨부파일 저장소
   - S3 호환 객체 스토리지
   - 첨부파일 관리
   - 백업 및 아카이브

### 애플리케이션 레이어

9. **Spring Boot** - REST API 서버
   - 메일 서버 통합 서비스
   - JWT 기반 인증
   - WebSocket 실시간 알림

10. **React Frontend** - 웹 메일 클라이언트
    - 현대적인 웹 메일 인터페이스
    - 실시간 알림
    - 첨부파일 관리

### 모니터링 시스템

11. **Prometheus + Grafana** - 메트릭 수집 및 시각화
12. **Loki + Promtail** - 로그 수집 및 분석

## 🚀 설치 및 설정

### 1. 환경 설정

```bash
# 저장소 클론
git clone <repository-url>
cd workith-mail

# 환경 설정 파일 복사
cp .env.mail-server.example .env.mail-server

# 환경 변수 편집
nano .env.mail-server
```

### 2. 필수 환경 변수 설정

```bash
# 기본 설정
MAIL_DOMAIN=workith.com
HOSTNAME=mail.workith.com
ADMIN_EMAIL=admin@workith.com

# 데이터베이스 비밀번호 (반드시 변경!)
DB_PASSWORD=your_secure_password_here

# MinIO 접근 키 (반드시 변경!)
MINIO_ROOT_USER=your_minio_user
MINIO_ROOT_PASSWORD=your_minio_password

# Rspamd 관리자 비밀번호
RSPAMD_PASSWORD=your_rspamd_password

# Grafana 관리자 비밀번호  
GRAFANA_PASSWORD=your_grafana_password
```

### 3. 시스템 시작

```bash
# 메일 서버 시작
./scripts/mail-server-control.sh start

# 상태 확인
./scripts/mail-server-control.sh status

# 통합 테스트 실행
./scripts/test-mail-server.sh
```

### 4. DNS 설정 (프로덕션 환경)

도메인의 DNS에 다음 레코드를 추가하세요:

```dns
; MX 레코드
workith.com.    3600    IN    MX    10    mail.workith.com.

; A 레코드  
mail.workith.com.    3600    IN    A    YOUR_SERVER_IP

; DKIM 레코드 (서버 시작 후 생성됨)
default._domainkey.workith.com.    3600    IN    TXT    "v=DKIM1; k=rsa; p=YOUR_PUBLIC_KEY"

; SPF 레코드
workith.com.    3600    IN    TXT    "v=spf1 mx ip4:YOUR_SERVER_IP -all"

; DMARC 레코드
_dmarc.workith.com.    3600    IN    TXT    "v=DMARC1; p=quarantine; ruf=mailto:dmarc@workith.com"
```

## 📖 사용법

### 웹 메일 클라이언트 사용

1. 브라우저에서 `http://localhost:3001` 접속
2. 테스트 계정으로 로그인:
   - 이메일: `test@workith.com`
   - 비밀번호: `test123`

### 메일 클라이언트 설정 (Outlook, Thunderbird 등)

**수신 설정 (IMAP):**
- 서버: `mail.workith.com` 또는 `localhost`
- 포트: `143` (STARTTLS) 또는 `993` (SSL)
- 보안: STARTTLS 권장

**발송 설정 (SMTP):**
- 서버: `mail.workith.com` 또는 `localhost`
- 포트: `587` (STARTTLS) 또는 `465` (SSL)
- 인증: 필요
- 보안: STARTTLS 권장

### API 사용 예제

```bash
# 메일 발송 API
curl -X POST http://localhost:8080/api/v1/messages \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer YOUR_JWT_TOKEN" \
  -d '{
    "from": "test@workith.com",
    "to": "admin@workith.com", 
    "subject": "API 테스트 메일",
    "content": "Spring Boot API를 통한 메일 발송 테스트입니다.",
    "html": false
  }'

# 메일 목록 조회
curl http://localhost:8080/api/v1/messages \
  -H "Authorization: Bearer YOUR_JWT_TOKEN"
```

## 📊 모니터링 및 관리

### 관리 인터페이스 접속

| 서비스 | URL | 기본 계정 | 용도 |
|--------|-----|-----------|------|
| 웹메일 | http://localhost:3001 | test@workith.com | 메일 클라이언트 |
| Swagger API | http://localhost:8080/swagger-ui.html | - | API 문서 |
| Rspamd | http://localhost:11334 | admin | 스팸 필터 관리 |
| MinIO | http://localhost:9001 | 설정에 따름 | 파일 저장소 관리 |
| Grafana | http://localhost:3000 | admin/admin | 시스템 모니터링 |
| Prometheus | http://localhost:9090 | - | 메트릭 조회 |

### 주요 모니터링 지표

**시스템 지표:**
- CPU 사용률
- 메모리 사용률  
- 디스크 사용률
- 네트워크 트래픽

**메일 서버 지표:**
- 발송/수신 메일 수
- 큐 대기 메일 수
- 스팸 차단율
- 바이러스 탐지 건수
- SMTP/IMAP 연결 수

**애플리케이션 지표:**
- API 응답 시간
- 에러율
- 사용자 세션 수
- 데이터베이스 연결 상태

### 로그 관리

```bash
# 전체 로그 확인
./scripts/mail-server-control.sh logs

# 특정 서비스 로그 확인
./scripts/mail-server-control.sh logs postfix
./scripts/mail-server-control.sh logs dovecot
./scripts/mail-server-control.sh logs spring-app

# 로그 파일 직접 확인
docker exec workith-postfix tail -f /var/log/mail/mail.log
docker exec workith-dovecot tail -f /var/log/dovecot/dovecot.log
```

## 🔐 보안 설정

### 1. SSL/TLS 인증서

**개발 환경 (자동 생성):**
```bash
# 개발용 자체 서명 인증서는 자동 생성됩니다
./scripts/mail-server-control.sh start
```

**프로덕션 환경 (Let's Encrypt):**
```bash
# Let's Encrypt 인증서 발급
certbot certonly --standalone -d mail.workith.com

# 인증서를 config/ssl/ 디렉토리에 복사
cp /etc/letsencrypt/live/mail.workith.com/* config/ssl/live/mail.workith.com/
```

### 2. 방화벽 설정

```bash
# UFW 방화벽 설정 (Ubuntu/Debian)
ufw allow 25/tcp    # SMTP
ufw allow 587/tcp   # SMTP Submission  
ufw allow 465/tcp   # SMTPS
ufw allow 143/tcp   # IMAP
ufw allow 993/tcp   # IMAPS
ufw allow 110/tcp   # POP3
ufw allow 995/tcp   # POP3S
ufw allow 80/tcp    # HTTP (웹메일)
ufw allow 443/tcp   # HTTPS (웹메일)
```

### 3. 사용자 비밀번호 정책

데이터베이스에서 사용자 비밀번호는 bcrypt로 암호화됩니다:

```sql
-- 새 사용자 생성 (비밀번호: newpassword123)
INSERT INTO virtual_users (domain_id, email, password, quota, enabled, full_name)
VALUES (
  1, 
  'newuser@workith.com', 
  '$2a$10$N9qo8uLOickgx2ZMRZoMye.IjQ2xVtRgJqRx7K4AGSpkBH9TnWkCq',
  1073741824,
  true,
  'New User'
);
```

### 4. 스팸 및 바이러스 차단

Rspamd 설정으로 다음 보안 기능이 활성화됩니다:

- 베이지안 스팸 필터링
- DKIM, SPF, DMARC 검증
- 바이러스 스캐닝 (ClamAV)
- IP 블랙리스트
- 레이트 제한

## 🔧 백업 및 복원

### 백업

```bash
# 전체 백업 실행
./scripts/mail-server-control.sh backup

# 백업 파일 위치
ls -la backups/$(date +%Y%m%d)_*/
```

백업에 포함되는 데이터:
- PostgreSQL 데이터베이스 덤프
- 메일 데이터 (Maildir)
- 설정 파일들
- DKIM 키

### 복원

```bash
# 서비스 중지
./scripts/mail-server-control.sh stop

# 데이터베이스 복원
docker run --rm -v workith-mail_postgres_data:/var/lib/postgresql/data \
  -v $(pwd)/backups/BACKUP_DIR:/backup postgres:15-alpine \
  psql -U mail_user -d mail_db -f /backup/database.sql

# 메일 데이터 복원  
docker run --rm -v workith-mail_mail_data:/data \
  -v $(pwd)/backups/BACKUP_DIR:/backup alpine \
  tar xzf /backup/mail_data.tar.gz -C /data

# 서비스 재시작
./scripts/mail-server-control.sh start
```

## 🐛 문제해결

### 일반적인 문제

**1. 서비스가 시작되지 않음**
```bash
# 서비스 상태 확인
./scripts/mail-server-control.sh health

# 로그 확인
./scripts/mail-server-control.sh logs

# 포트 충돌 확인
netstat -tlnp | grep -E "(25|587|143|993|8080|3001)"
```

**2. 메일 발송이 안됨**
```bash
# Postfix 큐 확인
docker exec workith-postfix postqueue -p

# SMTP 연결 테스트
telnet localhost 587

# 스팸 점수 확인 (Rspamd)
curl -X POST http://localhost:11334/checkv2 \
  -d 'Subject: Test Message

This is a test message.'
```

**3. 메일 수신이 안됨**
```bash
# Dovecot 상태 확인
docker exec workith-dovecot doveadm who

# LMTP 연결 테스트
docker exec workith-postfix postmap -q test@workith.com pgsql:/etc/postfix/pgsql-virtual-mailboxes.cf

# 메일박스 확인
docker exec workith-dovecot ls -la /var/mail/vhosts/workith.com/
```

**4. 데이터베이스 연결 오류**
```bash
# PostgreSQL 연결 테스트
docker exec workith-postgres psql -U mail_user -d mail_db -c "SELECT version();"

# 연결 설정 확인
docker exec workith-postfix postmap -q workith.com pgsql:/etc/postfix/pgsql-virtual-domains.cf
```

### 로그 위치

| 서비스 | 로그 위치 | 설명 |
|--------|-----------|------|
| Postfix | /var/log/mail/mail.log | SMTP 트랜잭션 로그 |
| Dovecot | /var/log/dovecot/dovecot.log | IMAP/POP3 접속 로그 |
| Rspamd | /var/log/rspamd/rspamd.log | 스팸 필터링 로그 |
| Spring Boot | Docker logs | 애플리케이션 로그 |
| PostgreSQL | Docker logs | 데이터베이스 로그 |

### 성능 최적화

**Postfix 최적화:**
```bash
# /etc/postfix/main.cf
postconf -e "default_process_limit = 100"
postconf -e "smtpd_process_limit = 100"
postconf -e "smtpd_client_connection_count_limit = 50"
```

**Dovecot 최적화:**
```bash
# /etc/dovecot/conf.d/10-master.conf
doveconf -n | grep process_limit
# service imap-login { process_limit = 100 }
# service imap { process_limit = 1024 }
```

**PostgreSQL 최적화:**
```sql
-- postgresql.conf
shared_buffers = 256MB
effective_cache_size = 1GB
work_mem = 4MB
maintenance_work_mem = 64MB
```

## 📚 추가 리소스

### 공식 문서
- [Postfix Documentation](http://www.postfix.org/documentation.html)
- [Dovecot Wiki](https://wiki.dovecot.org/)
- [Rspamd Documentation](https://rspamd.com/doc/)
- [ClamAV Documentation](https://www.clamav.net/documents/)

### 커뮤니티
- [Postfix Users Mailing List](http://www.postfix.org/lists.html)
- [Dovecot Community](https://dovecot.org/mailinglists.html)

### 관련 RFC 문서
- RFC 5321: Simple Mail Transfer Protocol (SMTP)
- RFC 3501: Internet Message Access Protocol (IMAP)
- RFC 6376: DomainKeys Identified Mail (DKIM)
- RFC 7208: Sender Policy Framework (SPF)

---

## 🤝 기여하기

이 프로젝트에 기여하고 싶으시다면:

1. 이슈를 먼저 등록해주세요
2. 기능 브랜치를 생성하세요
3. 테스트를 추가하고 실행하세요
4. 풀 리퀘스트를 제출하세요

## 📄 라이선스

이 프로젝트는 MIT 라이선스 하에 배포됩니다.

---

**Workith Mail Server - 엔터프라이즈급 메일 서버 솔루션**

더 자세한 정보나 지원이 필요하시면 [이슈 트래커](../../issues)를 통해 문의해주세요.