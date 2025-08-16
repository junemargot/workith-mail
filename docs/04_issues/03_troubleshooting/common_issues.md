# 일반적인 문제 해결 가이드

## 문서 정보

- **작성일**: 2024-08-14
- **버전**: 1.0
- **대상**: 개발자, 운영팀, 기술지원팀

## 1. 문제 해결 프로세스

### 1.1 문제 해결 단계

```
1단계: 문제 식별 및 분류
├── 증상 확인
├── 재현 가능성 점검
├── 영향 범위 파악
└── 우선순위 결정

2단계: 초기 진단
├── 로그 확인
├── 시스템 상태 점검
├── 네트워크 연결 확인
└── 최근 변경사항 검토

3단계: 근본 원인 분석
├── 문제 패턴 분석
├── 관련 시스템 조사
├── 타임라인 재구성
└── 가설 수립 및 검증

4단계: 해결책 적용
├── 임시 해결책 적용
├── 근본적 해결책 구현
├── 테스트 및 검증
└── 모니터링 강화

5단계: 문서화 및 예방
├── 해결 과정 문서화
├── 재발 방지 대책 수립
├── 관련자 공유
└── 프로세스 개선
```

### 1.2 에스컬레이션 규칙

| 문제 심각도   | 1차 대응 시간 | 에스컬레이션 조건                |
| ------------- | ------------- | -------------------------------- |
| P1 (Critical) | 15분          | 30분 내 해결 안 되면 상위 레벨   |
| P2 (High)     | 1시간         | 4시간 내 해결 안 되면 상위 레벨  |
| P3 (Medium)   | 4시간         | 24시간 내 해결 안 되면 상위 레벨 |
| P4 (Low)      | 24시간        | 1주일 내 해결 안 되면 상위 레벨  |

## 2. 인증 관련 문제

### 2.1 로그인 실패 문제

#### 2.1.1 문제: "로그인 정보가 올바르지 않습니다"

**증상**:

- SSO 로그인 시 지속적인 인증 실패
- 올바른 계정 정보임에도 로그인 불가

**원인 분석**:

```bash
# 1. SSO 서버 연결 상태 확인
curl -I https://sso.workith.com/health
# 예상 응답: HTTP/1.1 200 OK

# 2. 사용자 계정 상태 확인
SELECT status, last_login_at, failed_login_count
FROM user_schema.user
WHERE employee_id = 'E123456';

# 3. 세션 캐시 상태 확인
redis-cli GET "session:user:E123456"
```

**해결 방법**:

```bash
# Step 1: 캐시 무효화
redis-cli DEL "session:user:E123456"
redis-cli DEL "auth:failed:E123456"

# Step 2: 계정 잠금 해제 (관리자 권한 필요)
UPDATE user_schema.user
SET status = 'active',
    failed_login_count = 0,
    locked_until = NULL
WHERE employee_id = 'E123456';

# Step 3: SSO 연동 상태 확인
curl -X POST https://sso.workith.com/api/validate \
  -H "Content-Type: application/json" \
  -d '{"token": "test_token"}'
```

**예방 조치**:

- SSO 서버 헬스체크 자동화
- 계정 잠금 정책 적절히 설정
- 사용자 교육을 통한 비밀번호 관리 개선

#### 2.1.2 문제: "세션이 만료되었습니다"

**증상**:

- 작업 중 갑작스러운 로그아웃
- 세션 타임아웃이 너무 짧게 설정됨

**원인 분석**:

```bash
# Redis 세션 상태 확인
redis-cli TTL "session:jwt:abc123"

# 세션 설정 확인
grep -r "session.timeout" /etc/workith-mail/

# 애플리케이션 로그 확인
tail -n 100 /var/log/workith-mail/auth-service.log | grep "session"
```

**해결 방법**:

```yaml
# application.yml 설정 조정
spring:
  security:
    session:
      timeout: 28800 # 8시간
      maximum-sessions: 1
      expire-when-maximum-reached: true

server:
  servlet:
    session:
      timeout: 8h
```

### 2.2 토큰 관련 문제

#### 2.2.1 문제: JWT 토큰 검증 실패

**증상**:

- API 호출 시 401 Unauthorized 응답
- 토큰이 유효한데도 인증 실패

**진단 명령어**:

```bash
# JWT 토큰 디코딩 (개발 환경)
echo "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..." | base64 -d

# 토큰 만료 시간 확인
jwt decode eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...

# 시스템 시간 동기화 확인
ntpq -p
```

**해결 방법**:

```bash
# 시스템 시간 동기화
sudo ntpdate -s pool.ntp.org

# JWT 시크릿 키 확인
grep JWT_SECRET /etc/workith-mail/application.properties

# 토큰 재발급 요청
curl -X POST http://localhost:8081/api/v1/auth/refresh \
  -H "Authorization: Bearer {refresh_token}"
```

## 3. 메일 송수신 문제

### 3.1 메일 전송 실패

#### 3.1.1 문제: "메일 전송에 실패했습니다"

**증상**:

- 메일 전송 버튼 클릭 후 오류 메시지
- 발신자에게 반송 메일 수신

**진단 과정**:

```bash
# SMTP 서버 연결 테스트
telnet smtp.workith-mail.com 587
# 예상 응답: 220 smtp.workith-mail.com ESMTP

# 메일 큐 상태 확인
postqueue -p

# SMTP 로그 확인
tail -f /var/log/mail.log | grep "SMTP"

# 네트워크 연결 상태
netstat -an | grep :587
```

**일반적인 해결 방법**:

```bash
# 1. SMTP 서비스 재시작
sudo systemctl restart postfix

# 2. 방화벽 확인 및 포트 열기
sudo ufw allow 587/tcp
sudo ufw allow 465/tcp

# 3. DNS MX 레코드 확인
nslookup -type=MX workith-mail.com

# 4. 메일 큐 플러시
sudo postqueue -f
```

**설정 파일 확인**:

```bash
# /etc/postfix/main.cf 주요 설정
myhostname = smtp.workith-mail.com
mydomain = workith-mail.com
myorigin = $mydomain
inet_interfaces = all
inet_protocols = ipv4

# SMTP 인증 설정
smtpd_sasl_auth_enable = yes
smtpd_sasl_security_options = noanonymous
smtpd_sasl_local_domain = $myhostname
smtpd_recipient_restrictions = permit_sasl_authenticated,reject
```

#### 3.1.2 문제: 첨부파일이 있는 메일 전송 실패

**증상**:

- 첨부파일 없는 메일은 정상 전송
- 첨부파일 포함 시 전송 실패 또는 매우 느림

**진단 및 해결**:

```bash
# 첨부파일 크기 제한 확인
grep message_size_limit /etc/postfix/main.cf
# 기본값: message_size_limit = 10240000 (10MB)

# PHP/Java 업로드 제한 확인
grep upload_max_filesize /etc/php/php.ini
grep post_max_size /etc/php/php.ini

# 애플리케이션 설정 확인
grep max-file-size /etc/workith-mail/application.yml

# 해결: 제한값 증가
echo "message_size_limit = 52428800" >> /etc/postfix/main.cf  # 50MB
sudo postfix reload
```

### 3.2 메일 수신 문제

#### 3.2.1 문제: 메일이 도착하지 않음

**증상**:

- 외부에서 발송한 메일이 수신되지 않음
- 내부 메일은 정상 동작

**진단 절차**:

```bash
# 1. MX 레코드 확인
dig MX workith-mail.com

# 2. 포트 25 접근 가능성 테스트
telnet mail.workith-mail.com 25

# 3. 메일 로그 실시간 모니터링
tail -f /var/log/mail.log

# 4. 스팸 필터 상태 확인
amavisd-new status

# 5. 메일 큐 확인
mailq
```

**일반적인 해결책**:

```bash
# DNS 설정 업데이트
# MX 레코드: workith-mail.com -> mail.workith-mail.com (priority 10)
# A 레코드: mail.workith-mail.com -> SERVER_IP

# SPF 레코드 설정
# TXT 레코드: v=spf1 include:workith-mail.com -all

# DKIM 키 생성 및 등록
opendkim-genkey -t -s mail -d workith-mail.com

# 메일 서버 재시작
sudo systemctl restart postfix dovecot
```

#### 3.2.2 문제: 메일이 스팸함으로 분류됨

**증상**:

- 정상 메일이 스팸으로 처리됨
- 외부 메일이 스팸함에 도착

**스팸 필터 조정**:

```bash
# SpamAssassin 설정 확인
grep required_score /etc/spamassassin/local.cf
# 기본값: required_score 5.0

# 화이트리스트 추가
echo "whitelist_from *@trusted-domain.com" >> /etc/spamassassin/local.cf

# 베이지안 필터 훈련
sa-learn --spam /path/to/spam/folder
sa-learn --ham /path/to/ham/folder

# 설정 적용
sudo systemctl restart spamassassin
```

## 4. 데이터베이스 문제

### 4.1 연결 문제

#### 4.1.1 문제: "데이터베이스에 연결할 수 없습니다"

**증상**:

- 애플리케이션 시작 시 DB 연결 실패
- 간헐적인 연결 타임아웃

**진단 과정**:

```bash
# PostgreSQL 서비스 상태 확인
sudo systemctl status postgresql

# 연결 테스트
psql -h localhost -U workith_user -d workith_mail_db -c "SELECT version();"

# 연결 수 확인
psql -U postgres -c "SELECT count(*) FROM pg_stat_activity;"

# 설정 파일 확인
grep max_connections /etc/postgresql/14/main/postgresql.conf
grep listen_addresses /etc/postgresql/14/main/postgresql.conf
```

**해결 방법**:

```sql
-- 연결 수 증가
ALTER SYSTEM SET max_connections = '200';
SELECT pg_reload_conf();

-- 연결 풀 설정 확인 (application.yml)
spring:
  datasource:
    hikari:
      maximum-pool-size: 50
      minimum-idle: 10
      connection-timeout: 20000
      idle-timeout: 300000
      max-lifetime: 1200000
```

### 4.2 성능 문제

#### 4.2.1 문제: 쿼리 실행 속도가 느림

**증상**:

- 메일 목록 로딩이 오래 걸림
- 검색 결과가 느리게 나타남

**성능 분석**:

```sql
-- 슬로우 쿼리 식별
SELECT query, mean_time, calls, total_time
FROM pg_stat_statements
WHERE mean_time > 1000
ORDER BY mean_time DESC
LIMIT 10;

-- 인덱스 사용률 확인
SELECT indexname, idx_tup_read, idx_tup_fetch
FROM pg_stat_user_indexes
WHERE schemaname = 'mail_schema'
ORDER BY idx_tup_read DESC;

-- 테이블 통계 업데이트
ANALYZE mail_schema.message;
ANALYZE mail_schema.mailbox;
```

**최적화 방법**:

```sql
-- 필요한 인덱스 추가
CREATE INDEX CONCURRENTLY idx_message_received_date
ON mail_schema.message (received_date DESC);

-- 파티션 프루닝 확인
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM mail_schema.message
WHERE received_date >= '2024-08-01'::date;

-- 통계 정보 업데이트 자동화
-- crontab -e
-- 0 2 * * * psql -d workith_mail_db -c "ANALYZE;"
```

#### 4.2.2 문제: 데이터베이스 용량 부족

**증상**:

- 디스크 공간 부족 경고
- 새 데이터 입력 실패

**용량 분석**:

```sql
-- 테이블별 크기 확인
SELECT
    schemaname,
    tablename,
    pg_size_pretty(pg_total_relation_size(schemaname||'.'||tablename)) as size
FROM pg_tables
WHERE schemaname IN ('mail_schema', 'user_schema')
ORDER BY pg_total_relation_size(schemaname||'.'||tablename) DESC;

-- 파티션별 크기 확인
SELECT
    schemaname,
    tablename,
    pg_size_pretty(pg_relation_size(schemaname||'.'||tablename)) as size
FROM pg_tables
WHERE tablename LIKE 'message_%'
ORDER BY pg_relation_size(schemaname||'.'||tablename) DESC;
```

**정리 작업**:

```sql
-- 오래된 파티션 삭제 (3년 이상)
DROP TABLE IF EXISTS mail_schema.message_2021_01;
DROP TABLE IF EXISTS mail_schema.message_2021_02;

-- VACUUM 실행
VACUUM ANALYZE mail_schema.message;

-- 임시 파일 정리
SELECT pg_size_pretty(sum(size)) FROM pg_ls_dir_files('base/pgsql_tmp');
```

## 5. 파일 시스템 및 스토리지 문제

### 5.1 첨부파일 문제

#### 5.1.1 문제: 첨부파일 업로드 실패

**증상**:

- 파일 선택 후 업로드 진행되지 않음
- "파일 업로드 중 오류가 발생했습니다" 메시지

**진단 및 해결**:

```bash
# 디스크 공간 확인
df -h /var/workith-mail/attachments

# 권한 확인
ls -la /var/workith-mail/attachments
# 예상: drwxrwx--- workith-mail workith-mail

# 권한 수정
sudo chown -R workith-mail:workith-mail /var/workith-mail/attachments
sudo chmod -R 755 /var/workith-mail/attachments

# 임시 디렉토리 확인
ls -la /tmp | grep workith-mail

# 바이러스 스캐너 상태 확인
sudo systemctl status clamav-daemon
```

#### 5.1.2 문제: 첨부파일 다운로드 실패

**증상**:

- 다운로드 링크 클릭 시 404 오류
- 파일이 존재하지만 접근 불가

**해결 방법**:

```bash
# 파일 존재 여부 확인
find /var/workith-mail/attachments -name "*.pdf" -mtime -1

# 심볼릭 링크 확인
ls -la /var/workith-mail/attachments | grep "^l"

# 웹 서버 설정 확인 (nginx)
grep -r "attachments" /etc/nginx/sites-available/

# 올바른 nginx 설정 예시
location /attachments/ {
    alias /var/workith-mail/attachments/;
    internal;
    add_header Content-Disposition attachment;
}
```

### 5.2 백업 및 복구 문제

#### 5.2.1 문제: 백업 작업 실패

**증상**:

- 정기 백업이 실행되지 않음
- 백업 파일이 생성되지 않음

**백업 상태 확인**:

```bash
# cron 작업 확인
crontab -l | grep backup

# 백업 로그 확인
tail -f /var/log/workith-mail/backup.log

# 백업 스크립트 수동 실행
sudo /opt/workith-mail/scripts/backup-daily.sh

# 백업 파일 확인
ls -la /backup/workith-mail/
```

**일반적인 백업 스크립트**:

```bash
#!/bin/bash
# /opt/workith-mail/scripts/backup-daily.sh

BACKUP_DIR="/backup/workith-mail"
DATE=$(date +%Y%m%d_%H%M%S)

# 데이터베이스 백업
pg_dump -h localhost -U workith_user workith_mail_db > \
  "${BACKUP_DIR}/db_backup_${DATE}.sql"

# 첨부파일 백업
rsync -av --delete /var/workith-mail/attachments/ \
  "${BACKUP_DIR}/attachments_${DATE}/"

# 오래된 백업 파일 삭제 (30일 이상)
find "${BACKUP_DIR}" -name "*.sql" -mtime +30 -delete
find "${BACKUP_DIR}" -name "attachments_*" -mtime +30 -exec rm -rf {} \;

# 백업 결과 로그
echo "$(date): Backup completed successfully" >> /var/log/workith-mail/backup.log
```

## 6. 네트워크 및 연결 문제

### 6.1 외부 연결 문제

#### 6.1.1 문제: ECM 시스템 연동 실패

**증상**:

- 파일 업로드 시 ECM 연동 오류
- "외부 시스템과 연결할 수 없습니다" 메시지

**진단 과정**:

```bash
# ECM 서버 연결 테스트
curl -I https://ecm.workith.com/api/health
telnet ecm.workith.com 443

# DNS 해결 확인
nslookup ecm.workith.com

# 방화벽 규칙 확인
sudo iptables -L | grep -E "(443|80)"

# 애플리케이션 로그 확인
tail -f /var/log/workith-mail/integration.log | grep ECM
```

**해결 방법**:

```bash
# 방화벽 규칙 추가
sudo ufw allow out 443/tcp
sudo ufw allow out 80/tcp

# DNS 설정 확인
grep nameserver /etc/resolv.conf

# SSL 인증서 확인
openssl s_client -connect ecm.workith.com:443 -servername ecm.workith.com

# Circuit Breaker 상태 확인 (애플리케이션 로그)
grep "Circuit Breaker" /var/log/workith-mail/application.log
```

### 6.2 내부 네트워크 문제

#### 6.2.1 문제: 서비스 간 통신 실패

**증상**:

- 마이크로서비스 간 API 호출 실패
- 로드밸런서에서 502 Bad Gateway 오류

**서비스 상태 확인**:

```bash
# 서비스 상태 확인
sudo systemctl status workith-mail-auth
sudo systemctl status workith-mail-core
sudo systemctl status workith-mail-user

# 포트 상태 확인
netstat -tlnp | grep -E "(8081|8082|8083)"

# 로드밸런서 설정 확인
nginx -t
cat /etc/nginx/sites-available/workith-mail
```

**nginx 로드밸런서 설정 예시**:

```nginx
upstream auth-service {
    server localhost:8081;
}

upstream mail-service {
    server localhost:8082 max_fails=3 fail_timeout=30s;
}

server {
    listen 80;
    server_name api.workith-mail.com;

    location /api/v1/auth/ {
        proxy_pass http://auth-service;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_connect_timeout 10s;
        proxy_send_timeout 30s;
        proxy_read_timeout 30s;
    }
}
```

## 7. 캐시 관련 문제

### 7.1 Redis 연결 문제

#### 7.1.1 문제: "캐시 서버에 연결할 수 없습니다"

**증상**:

- 세션 정보 조회 실패
- 캐시된 데이터 접근 불가

**진단 및 해결**:

```bash
# Redis 서비스 상태 확인
sudo systemctl status redis-server

# Redis 연결 테스트
redis-cli ping
# 예상 응답: PONG

# Redis 설정 확인
grep -E "(bind|port)" /etc/redis/redis.conf

# 연결 수 확인
redis-cli info clients

# 메모리 사용량 확인
redis-cli info memory
```

**일반적인 해결책**:

```bash
# Redis 재시작
sudo systemctl restart redis-server

# 설정 파일 수정
# /etc/redis/redis.conf
bind 127.0.0.1 ::1
port 6379
timeout 300
maxmemory 2gb
maxmemory-policy allkeys-lru

# 연결 풀 설정 확인 (application.yml)
spring:
  redis:
    host: localhost
    port: 6379
    timeout: 2000ms
    lettuce:
      pool:
        max-active: 50
        max-idle: 20
        min-idle: 5
```

## 8. 모니터링 및 로깅 문제

### 8.1 로그 수집 문제

#### 8.1.1 문제: 애플리케이션 로그가 기록되지 않음

**증상**:

- 로그 파일이 생성되지 않음
- 에러 발생 시에도 로그 없음

**로그 설정 확인**:

```bash
# 로그 디렉토리 권한 확인
ls -la /var/log/workith-mail/
# 예상: drwxrwxr-x workith-mail workith-mail

# logback 설정 확인
cat /etc/workith-mail/logback-spring.xml

# 디스크 공간 확인
df -h /var/log/

# 로그 로테이션 확인
cat /etc/logrotate.d/workith-mail
```

**logback 설정 예시**:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<configuration>
    <property name="LOG_DIR" value="/var/log/workith-mail"/>

    <appender name="FILE" class="ch.qos.logback.core.rolling.RollingFileAppender">
        <file>${LOG_DIR}/application.log</file>
        <rollingPolicy class="ch.qos.logback.core.rolling.TimeBasedRollingPolicy">
            <fileNamePattern>${LOG_DIR}/application.%d{yyyy-MM-dd}.log</fileNamePattern>
            <maxHistory>30</maxHistory>
        </rollingPolicy>
        <encoder>
            <pattern>%d{HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n</pattern>
        </encoder>
    </appender>

    <logger name="com.workith.mail" level="DEBUG"/>
    <root level="INFO">
        <appender-ref ref="FILE"/>
    </root>
</configuration>
```

## 9. 성능 최적화 문제

### 9.1 메모리 관련 문제

#### 9.1.1 문제: OutOfMemoryError 발생

**증상**:

- Java 애플리케이션 갑작스런 종료
- "Cannot allocate memory" 오류

**메모리 분석**:

```bash
# JVM 메모리 사용량 확인
jstat -gc -t $(pgrep -f workith-mail-service) 5s

# 힙 덤프 생성
jcmd $(pgrep -f workith-mail-service) GC.run_finalization
jcmd $(pgrep -f workith-mail-service) VM.classloader_stats

# 시스템 메모리 확인
free -h
cat /proc/meminfo | grep -E "(MemTotal|MemAvailable|MemFree)"
```

**JVM 튜닝**:

```bash
# JAVA_OPTS 설정
export JAVA_OPTS="-Xms2g -Xmx4g -XX:NewRatio=2 -XX:+UseG1GC -XX:MaxGCPauseMillis=200"

# GC 로그 활성화
export JAVA_OPTS="$JAVA_OPTS -Xloggc:/var/log/workith-mail/gc.log -XX:+PrintGCDetails"

# 서비스 재시작
sudo systemctl restart workith-mail-service
```

## 10. 자주 묻는 질문 (FAQ)

### 10.1 일반적인 질문들

**Q1: 메일 전송 후 상대방이 받지 못했다고 하는데 어떻게 확인하나요?**

A1: 다음 단계로 확인하세요:

```bash
# 1. 발송 로그 확인
grep "recipient@domain.com" /var/log/mail.log

# 2. 반송 메일 확인
grep "bounced" /var/log/mail.log | tail -10

# 3. 메일 큐 상태 확인
mailq | grep "recipient@domain.com"

# 4. DNS MX 레코드 확인
dig MX domain.com
```

**Q2: 시스템이 느려졌는데 어디서부터 확인해야 하나요?**

A2: 성능 체크포인트:

```bash
# 1. 시스템 리소스 확인
top
htop
iotop

# 2. 데이터베이스 성능 확인
SELECT * FROM pg_stat_activity WHERE state = 'active';

# 3. 네트워크 연결 상태
netstat -an | grep ESTABLISHED | wc -l

# 4. 로그 에러 확인
tail -f /var/log/workith-mail/*.log | grep -i error
```

**Q3: 사용자가 로그인할 수 없다고 하는데 어떻게 도와줘야 하나요?**

A3: 단계별 확인:

```bash
# 1. 계정 상태 확인
SELECT status, locked_until FROM user_schema.user WHERE employee_id = 'E123456';

# 2. 최근 로그인 시도 확인
SELECT * FROM auth_schema.login_history
WHERE employee_id = 'E123456'
ORDER BY attempted_at DESC LIMIT 5;

# 3. 브라우저 캐시 클리어 안내
# 4. 다른 기기에서 테스트 요청
```

### 10.2 긴급상황 대응

**시스템 전체 중단 시 우선순위**:

1. 사용자 공지 (즉시)
2. 근본 원인 파악 (15분 이내)
3. 임시 복구 조치 (30분 이내)
4. 완전 복구 (2시간 이내)
5. 사후 분석 및 재발 방지

**연락처 정보**:

- 긴급 상황: 24x7 운영팀 (내선 911)
- 기술 지원: 개발팀 리드
- 경영진 보고: 프로젝트 매니저

---

**문서 작성자**: [기술지원팀]  
**문서 검토자**: [운영팀장], [개발팀 리드]  
**최종 승인자**: [기술 이사]  
**다음 업데이트**: 2024-11-14  
**관련 문서**: 시스템 아키텍처, 운영 매뉴얼, 장애 대응 가이드
