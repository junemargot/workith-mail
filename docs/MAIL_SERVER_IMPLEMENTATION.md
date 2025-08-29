# Workith Mail Server - Postfix/Dovecot 구현 가이드

## 📋 개요

Workith Mail 프로젝트에 **실제 메일 서버(Postfix/Dovecot)**를 구현하여 SMTP provider 모드에서 완전한 이메일 송수신이 가능하도록 구성했습니다.

## 🏗️ 아키텍처

### 핵심 구성 요소

1. **Postfix** - SMTP 메일 전송 에이전트 (MTA)
   - 포트: 25 (SMTP), 587 (Submission), 465 (SMTPS)
   - PostgreSQL 연동으로 가상 사용자/도메인 관리
   - SASL 인증 (Dovecot 연동)
   - TLS/SSL 암호화

2. **Dovecot** - IMAP/POP3 서버
   - 포트: 143 (IMAP), 993 (IMAPS), 110 (POP3), 995 (POP3S)
   - LMTP 프로토콜로 Postfix와 통합
   - PostgreSQL 기반 사용자 인증
   - Maildir 형식 메일 저장

3. **Rspamd** - 스팸 필터링
   - 베이지안 필터링
   - DKIM/SPF/DMARC 검증
   - 한국어 스팸 규칙 최적화

4. **ClamAV** - 바이러스 스캐너
5. **OpenDKIM** - DKIM 서명 및 검증

## 📁 프로젝트 구조

```
workith-mail/
├── docker/
│   ├── postfix/           # Postfix 설정
│   │   ├── Dockerfile
│   │   ├── docker-entrypoint.sh
│   │   ├── supervisord.conf
│   │   ├── main.cf
│   │   └── master.cf
│   ├── dovecot/          # Dovecot 설정
│   │   ├── Dockerfile
│   │   ├── docker-entrypoint.sh
│   │   ├── dovecot.conf
│   │   └── conf.d/
│   └── opendkim/         # OpenDKIM 설정
├── sql/
│   └── mail-server-schema.sql  # 메일 서버 DB 스키마
├── backend/src/main/java/com/workith/mail/mailserver/
│   ├── entity/           # JPA 엔티티
│   ├── repository/       # Spring Data JPA
│   ├── service/          # 비즈니스 로직
│   └── controller/       # REST API
├── scripts/
│   ├── start-mail-server.sh    # 메일 서버 시작
│   └── test-mail-server.sh     # 통합 테스트
└── docker-compose.mail-server.yml  # 전체 스택

```

## 🚀 시작하기

### 1. 환경 설정

```bash
# 환경 변수 파일 생성
cp .env.mail-server.example .env.mail-server

# 필요한 값 수정
vim .env.mail-server
```

### 2. 메일 서버 시작

```bash
# 메일 서버 시작
./scripts/start-mail-server.sh

# 또는 Docker Compose 직접 실행
docker-compose -f docker-compose.mail-server.yml up -d
```

### 3. 테스트 실행

```bash
# 통합 테스트
./scripts/test-mail-server.sh
```

## 💻 Spring Boot 통합

### mail.provider=smtp 설정 시 활성화

```yaml
# application-smtp.yml
mail:
  provider: smtp
  smtp:
    host: postfix
    port: 587
  imap:
    host: dovecot
    port: 143
```

### 주요 서비스 클래스

1. **SmtpMailServerService** - EmailService 인터페이스 구현
2. **ImapService** - IMAP을 통한 메일 수신
3. **VirtualUserService** - 가상 사용자 관리
4. **MailServerIntegrationService** - 통합 관리

## 📊 데이터베이스 스키마

### 주요 테이블

- `virtual_domains` - 가상 도메인
- `virtual_users` - 가상 사용자 (bcrypt 암호화)
- `virtual_aliases` - 이메일 별칭
- `mail_logs` - 메일 발송/수신 로그
- `mail_statistics` - 통계 정보

## 🔐 보안 기능

1. **인증**
   - SASL 인증 (Dovecot 제공)
   - OAuth2 사용자 자동 동기화
   - bcrypt 비밀번호 해싱

2. **암호화**
   - TLS/SSL 지원
   - STARTTLS 강제

3. **스팸/바이러스 차단**
   - Rspamd 스팸 필터
   - ClamAV 바이러스 스캔
   - SPF/DKIM/DMARC 검증

4. **발송 제한**
   - 시간당/일일 발송 제한
   - 사용자별 할당량 관리

## 📡 API 엔드포인트

### 메일 서버 관리

```
POST   /api/v1/mailserver/users          # 사용자 생성
GET    /api/v1/mailserver/users          # 사용자 목록
PUT    /api/v1/mailserver/users/{email}  # 사용자 수정
DELETE /api/v1/mailserver/users/{email}  # 사용자 삭제

GET    /api/v1/mailserver/domains        # 도메인 목록
POST   /api/v1/mailserver/domains        # 도메인 추가

GET    /api/v1/mailserver/logs           # 메일 로그
GET    /api/v1/mailserver/stats          # 통계 정보
```

## 🌐 DNS 설정

프로덕션 환경에서 필요한 DNS 레코드:

```dns
; MX 레코드
workith.com.  IN  MX  10  mail.workith.com.

; A 레코드
mail          IN  A   YOUR_SERVER_IP

; SPF 레코드
@             IN  TXT "v=spf1 mx a ip4:YOUR_SERVER_IP ~all"

; DKIM 레코드 (OpenDKIM 로그에서 확인)
default._domainkey  IN  TXT  "v=DKIM1; k=rsa; p=..."

; DMARC 레코드
_dmarc        IN  TXT "v=DMARC1; p=quarantine; rua=mailto:dmarc@workith.com"
```

## 🔧 운영 명령

### Docker 관리

```bash
# 로그 확인
docker-compose -f docker-compose.mail-server.yml logs -f

# 특정 서비스 로그
docker logs -f workith-mail-postfix
docker logs -f workith-mail-dovecot

# 서비스 재시작
docker-compose -f docker-compose.mail-server.yml restart postfix

# 전체 중지
docker-compose -f docker-compose.mail-server.yml down
```

### 메일 큐 관리

```bash
# Postfix 큐 확인
docker exec workith-mail-postfix postqueue -p

# 큐 비우기
docker exec workith-mail-postfix postsuper -d ALL

# 메일 재전송
docker exec workith-mail-postfix postqueue -f
```

### 사용자 관리

```bash
# PostgreSQL 접속
docker exec -it workith-mail-postgres psql -U mail_user -d mail_db

# 사용자 추가 (SQL)
INSERT INTO virtual_users (domain_id, email, password, name) 
VALUES (1, 'user@workith.com', '$2a$10$...', 'User Name');
```

## 📈 모니터링

### 접속 URL

- **Rspamd Web UI**: http://localhost:11334
- **MinIO Console**: http://localhost:9001
- **Spring Boot Actuator**: http://localhost:8080/actuator

### 헬스체크

```bash
# SMTP 연결 테스트
telnet localhost 587

# IMAP 연결 테스트
telnet localhost 143

# API 헬스체크
curl http://localhost:8080/actuator/health
```

## ⚠️ 주의사항

1. **포트 25 차단**: 많은 ISP/클라우드에서 포트 25를 차단합니다. 587 포트 사용을 권장합니다.
2. **SSL 인증서**: 프로덕션에서는 Let's Encrypt 등으로 실제 인증서를 발급받으세요.
3. **DNS 설정**: MX, SPF, DKIM, DMARC 레코드 설정이 필수입니다.
4. **IP 평판**: 새 IP는 스팸으로 분류될 수 있습니다. 천천히 발송량을 늘리세요.
5. **백업**: 정기적인 메일 데이터 백업을 구성하세요.

## 🐛 문제 해결

### Postfix가 시작되지 않을 때

```bash
# 설정 확인
docker exec workith-mail-postfix postfix check

# 로그 확인
docker exec workith-mail-postfix tail -f /var/log/mail.log
```

### Dovecot 인증 실패

```bash
# 인증 테스트
docker exec workith-mail-dovecot doveadm auth test user@workith.com

# SQL 쿼리 테스트
docker exec workith-mail-dovecot doveadm user user@workith.com
```

### 메일이 스팸으로 분류될 때

1. SPF, DKIM, DMARC 레코드 확인
2. IP 평판 확인 (MXToolbox 등)
3. 메일 헤더 분석
4. Rspamd 로그 확인

## 📚 참고 자료

- [Postfix Documentation](http://www.postfix.org/documentation.html)
- [Dovecot Wiki](https://wiki.dovecot.org/)
- [Rspamd Documentation](https://rspamd.com/doc/)
- [Docker Mail Server](https://github.com/docker-mailserver/docker-mailserver)

## 🤝 기여

문제 발견 시 Issue를 생성하거나 Pull Request를 보내주세요.

## 📄 라이선스

Workith Mail Server는 MIT 라이선스를 따릅니다.