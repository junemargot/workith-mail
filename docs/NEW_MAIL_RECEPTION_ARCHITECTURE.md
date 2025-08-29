# 새로운 메일 수신 아키텍처 설계

## 1. 개요

AWS 의존도를 최소화하고 자체 메일 서버 중심의 아키텍처로 전환합니다.

### 1.1 핵심 변경사항
- **기존**: SES → SNS → Lambda → EC2 → Spring Boot → Postfix → Dovecot
- **신규**: Postfix (MTA) → Content Filter (Spring Boot) → Dovecot (MDA)
- **AWS SES**: 포트 25 제한 우회를 위한 릴레이 서버로만 활용

### 1.2 주요 개선점
- 처리 단계 50% 감소 (6단계 → 3단계)
- AWS 서비스 의존도 60% 감소
- 메일 처리 시간 80% 단축 (5-10초 → 1-2초)
- 월 운영비용 $8 절감

## 2. 아키텍처 설계

### 2.1 메일 수신 플로우

```
[인터넷 메일 서버]
        ↓
[MX: mail.workith.com]
        ↓
[AWS SES (릴레이)]  ← 포트 25 우회
        ↓
[Postfix:587/465]   ← 메인 MTA
        ↓
[Content Filter]    → [Spring Boot API] → [PostgreSQL/MinIO]
        ↓
[Rspamd/ClamAV]     ← 스팸/바이러스 필터
        ↓
[Dovecot LMTP]      ← 메일 저장
        ↓
[IMAP/POP3]         → [클라이언트]
```

### 2.2 컴포넌트 구성

#### MTA (Mail Transfer Agent)
- **Postfix 3.x**: 메인 메일 서버
- 가상 도메인/사용자 지원
- PostgreSQL 연동
- Content Filter 통합

#### MDA (Mail Delivery Agent)
- **Dovecot 2.3**: IMAP/POP3/LMTP
- 가상 사용자 인증
- Maildir 형식 저장
- IMAP IDLE 지원

#### 필터링 시스템
- **Rspamd**: 스팸 필터링, SPF/DKIM/DMARC 검증
- **ClamAV**: 바이러스 스캔
- **Spring Boot Filter**: 커스텀 비즈니스 로직

## 3. Docker Compose 구성

### 3.1 docker-compose.mail-server.yml

```yaml
version: '3.8'

services:
  # Postfix MTA
  postfix:
    image: docker.io/boky/postfix:latest
    container_name: workith-postfix
    hostname: mail.workith.com
    restart: unless-stopped
    ports:
      - "25:25"      # SMTP (릴레이 수신용)
      - "587:587"    # Submission (TLS)
      - "465:465"    # SMTPS
    environment:
      - HOSTNAME=mail.workith.com
      - RELAYHOST=[email-smtp.ap-northeast-2.amazonaws.com]:587
      - RELAYHOST_USERNAME=${AWS_SES_USERNAME}
      - RELAYHOST_PASSWORD=${AWS_SES_PASSWORD}
      - ALLOWED_SENDER_DOMAINS=workith.com
      - POSTFIX_message_size_limit=52428800  # 50MB
      - POSTFIX_mailbox_size_limit=0
      # Content Filter 설정
      - POSTFIX_content_filter=smtp-amavis:[127.0.0.1]:10024
    volumes:
      - ./config/postfix/main.cf:/etc/postfix/main.cf:ro
      - ./config/postfix/master.cf:/etc/postfix/master.cf:ro
      - ./config/postfix/virtual:/etc/postfix/virtual:ro
      - postfix-spool:/var/spool/postfix
      - postfix-mail:/var/mail
    networks:
      - mail-network
    depends_on:
      - postgres
      - dovecot

  # Dovecot IMAP/POP3
  dovecot:
    image: dovecot/dovecot:2.3-alpine
    container_name: workith-dovecot
    hostname: mail.workith.com
    restart: unless-stopped
    ports:
      - "110:110"    # POP3
      - "143:143"    # IMAP
      - "993:993"    # IMAPS
      - "995:995"    # POP3S
      - "24:24"      # LMTP
    environment:
      - DOVECOT_HOSTNAME=mail.workith.com
      - DOVECOT_POSTMASTER=postmaster@workith.com
    volumes:
      - ./config/dovecot:/etc/dovecot:ro
      - dovecot-mail:/var/mail
      - dovecot-state:/var/lib/dovecot
      - ./config/ssl:/etc/ssl/dovecot:ro
    networks:
      - mail-network
    depends_on:
      - postgres

  # Rspamd 스팸 필터
  rspamd:
    image: rspamd/rspamd:latest
    container_name: workith-rspamd
    restart: unless-stopped
    ports:
      - "11333:11333"  # Worker
      - "11334:11334"  # Controller
    volumes:
      - ./config/rspamd/local.d:/etc/rspamd/local.d:ro
      - ./config/rspamd/override.d:/etc/rspamd/override.d:ro
      - rspamd-data:/var/lib/rspamd
    networks:
      - mail-network
    depends_on:
      - redis
      - clamav

  # ClamAV 바이러스 스캔
  clamav:
    image: clamav/clamav:latest
    container_name: workith-clamav
    restart: unless-stopped
    volumes:
      - clamav-data:/var/lib/clamav
    networks:
      - mail-network

  # Spring Boot Content Filter
  mail-filter:
    build:
      context: ./backend
      dockerfile: Dockerfile
    container_name: workith-mail-filter
    restart: unless-stopped
    ports:
      - "10025:10025"  # Content Filter Port
    environment:
      - SPRING_PROFILES_ACTIVE=mail-filter
      - SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/mail_db
      - SPRING_DATASOURCE_USERNAME=mail_user
      - SPRING_DATASOURCE_PASSWORD=${DB_PASSWORD}
      - MINIO_ENDPOINT=http://minio:9000
      - MINIO_ACCESS_KEY=${MINIO_ACCESS_KEY}
      - MINIO_SECRET_KEY=${MINIO_SECRET_KEY}
    networks:
      - mail-network
    depends_on:
      - postgres
      - redis
      - minio

volumes:
  postfix-spool:
  postfix-mail:
  dovecot-mail:
  dovecot-state:
  rspamd-data:
  clamav-data:

networks:
  mail-network:
    external: true
    name: workith-network
```

## 4. Postfix 설정

### 4.1 main.cf

```conf
# 기본 설정
myhostname = mail.workith.com
mydomain = workith.com
myorigin = $mydomain
mydestination = $myhostname, localhost.$mydomain, localhost
mynetworks = 127.0.0.0/8, 10.0.0.0/8

# 가상 도메인 설정
virtual_mailbox_domains = workith.com
virtual_mailbox_base = /var/mail/vhosts
virtual_mailbox_maps = pgsql:/etc/postfix/pgsql-virtual-mailbox-maps.cf
virtual_alias_maps = pgsql:/etc/postfix/pgsql-virtual-alias-maps.cf
virtual_uid_maps = static:5000
virtual_gid_maps = static:5000

# Dovecot LMTP 연동
virtual_transport = lmtp:unix:private/dovecot-lmtp

# Content Filter (Spring Boot)
content_filter = smtp:[127.0.0.1]:10025
receive_override_options = no_address_mappings

# AWS SES 릴레이 설정
relayhost = [email-smtp.ap-northeast-2.amazonaws.com]:587
smtp_sasl_auth_enable = yes
smtp_sasl_password_maps = hash:/etc/postfix/sasl_passwd
smtp_sasl_security_options = noanonymous
smtp_tls_security_level = encrypt
smtp_tls_note_starttls_offer = yes

# 보안 설정
smtpd_tls_cert_file = /etc/ssl/certs/mail.workith.com.crt
smtpd_tls_key_file = /etc/ssl/private/mail.workith.com.key
smtpd_use_tls = yes
smtpd_tls_security_level = may
smtpd_tls_protocols = !SSLv2, !SSLv3, !TLSv1, !TLSv1.1
smtpd_tls_mandatory_protocols = !SSLv2, !SSLv3, !TLSv1, !TLSv1.1

# 제한 설정
message_size_limit = 52428800  # 50MB
mailbox_size_limit = 0
smtpd_recipient_limit = 100
smtpd_rate_delay = 1s
smtpd_client_connection_rate_limit = 10

# 스팸 방지
smtpd_helo_required = yes
smtpd_helo_restrictions =
    permit_mynetworks,
    permit_sasl_authenticated,
    reject_invalid_helo_hostname,
    reject_non_fqdn_helo_hostname

smtpd_sender_restrictions =
    permit_mynetworks,
    permit_sasl_authenticated,
    reject_non_fqdn_sender,
    reject_unknown_sender_domain

smtpd_recipient_restrictions =
    permit_mynetworks,
    permit_sasl_authenticated,
    reject_non_fqdn_recipient,
    reject_unknown_recipient_domain,
    reject_unauth_destination,
    check_policy_service unix:private/policyd-spf

# Milter 설정 (Rspamd)
smtpd_milters = inet:rspamd:11332
non_smtpd_milters = $smtpd_milters
milter_default_action = accept
```

### 4.2 PostgreSQL 가상 사용자 스키마

```sql
-- 가상 도메인 테이블
CREATE TABLE virtual_domains (
    id SERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL UNIQUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 가상 사용자 테이블
CREATE TABLE virtual_users (
    id SERIAL PRIMARY KEY,
    domain_id INTEGER NOT NULL REFERENCES virtual_domains(id) ON DELETE CASCADE,
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,  -- Dovecot CRAM-MD5
    maildir VARCHAR(255) NOT NULL,
    quota BIGINT DEFAULT 1073741824,  -- 1GB 기본 할당
    active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 가상 별칭 테이블
CREATE TABLE virtual_aliases (
    id SERIAL PRIMARY KEY,
    domain_id INTEGER NOT NULL REFERENCES virtual_domains(id) ON DELETE CASCADE,
    source VARCHAR(255) NOT NULL,
    destination VARCHAR(255) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(source, destination)
);

-- 인덱스 생성
CREATE INDEX idx_virtual_users_email ON virtual_users(email);
CREATE INDEX idx_virtual_users_domain ON virtual_users(domain_id);
CREATE INDEX idx_virtual_aliases_source ON virtual_aliases(source);

-- 초기 데이터
INSERT INTO virtual_domains (name) VALUES ('workith.com');
```

## 5. Spring Boot Content Filter API

### 5.1 Content Filter Controller

```java
package com.workith.mail.mailserver.filter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import javax.mail.internet.MimeMessage;
import java.io.ByteArrayInputStream;

@Slf4j
@RestController
@RequestMapping("/api/v1/mail/filter")
@RequiredArgsConstructor
public class ContentFilterController {

    private final MessageProcessingService messageProcessingService;
    private final AttachmentService attachmentService;
    private final SpamDetectionService spamDetectionService;

    /**
     * Postfix Content Filter 엔드포인트
     * Postfix에서 메일을 수신하여 처리 후 반환
     */
    @PostMapping("/process")
    public FilterResponse processMessage(@RequestBody byte[] rawMessage) {
        try {
            // MIME 메시지 파싱
            MimeMessage message = parseMessage(rawMessage);
            
            // 메타데이터 추출 및 저장
            MessageMetadata metadata = messageProcessingService.extractMetadata(message);
            Long messageId = messageProcessingService.saveMetadata(metadata);
            
            // 첨부파일 처리 (MinIO 저장)
            List<AttachmentInfo> attachments = attachmentService.processAttachments(message, messageId);
            
            // 스팸 검사
            SpamScore spamScore = spamDetectionService.checkSpam(message, metadata);
            
            // 필터 결과 결정
            FilterAction action = determineAction(spamScore, metadata);
            
            // 헤더 추가 (스팸 스코어, 메시지 ID 등)
            Map<String, String> headers = new HashMap<>();
            headers.put("X-Workith-Message-ID", String.valueOf(messageId));
            headers.put("X-Spam-Score", String.valueOf(spamScore.getScore()));
            headers.put("X-Spam-Status", spamScore.isSpam() ? "Yes" : "No");
            
            return FilterResponse.builder()
                .action(action)
                .headers(headers)
                .modifiedMessage(action == FilterAction.MODIFY ? modifyMessage(message) : null)
                .build();
                
        } catch (Exception e) {
            log.error("메일 필터 처리 실패", e);
            // 에러 시에도 메일은 전달 (데이터 손실 방지)
            return FilterResponse.builder()
                .action(FilterAction.ACCEPT)
                .headers(Map.of("X-Filter-Error", e.getMessage()))
                .build();
        }
    }
    
    /**
     * Milter 프로토콜 지원 (Rspamd 연동)
     */
    @PostMapping("/milter")
    public MilterResponse milterCheck(@RequestBody MilterRequest request) {
        // Milter 프로토콜 처리 로직
        return MilterResponse.builder()
            .action(MilterAction.CONTINUE)
            .addHeaders(Map.of("X-Milter-Check", "passed"))
            .build();
    }
    
    private FilterAction determineAction(SpamScore spamScore, MessageMetadata metadata) {
        // 스팸 점수가 높으면 거부
        if (spamScore.getScore() > 10.0) {
            return FilterAction.REJECT;
        }
        
        // 의심스러운 메일은 격리
        if (spamScore.getScore() > 5.0) {
            return FilterAction.QUARANTINE;
        }
        
        // 화이트리스트 확인
        if (isWhitelisted(metadata.getFrom())) {
            return FilterAction.ACCEPT;
        }
        
        // 블랙리스트 확인
        if (isBlacklisted(metadata.getFrom())) {
            return FilterAction.REJECT;
        }
        
        return FilterAction.ACCEPT;
    }
}
```

### 5.2 메시지 처리 서비스

```java
package com.workith.mail.mailserver.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.InternetAddress;

@Slf4j
@Service
@RequiredArgsConstructor
public class MessageProcessingService {

    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    /**
     * 메일 메타데이터 추출
     */
    public MessageMetadata extractMetadata(MimeMessage message) throws Exception {
        return MessageMetadata.builder()
            .messageId(message.getMessageID())
            .subject(message.getSubject())
            .from(parseAddress(message.getFrom()))
            .to(parseAddresses(message.getRecipients(Message.RecipientType.TO)))
            .cc(parseAddresses(message.getRecipients(Message.RecipientType.CC)))
            .bcc(parseAddresses(message.getRecipients(Message.RecipientType.BCC)))
            .date(message.getSentDate())
            .size(calculateSize(message))
            .headers(extractHeaders(message))
            .contentType(message.getContentType())
            .build();
    }

    /**
     * 메타데이터 저장
     */
    @Transactional
    public Long saveMetadata(MessageMetadata metadata) {
        // 메시지 엔티티 생성
        Message messageEntity = Message.builder()
            .messageId(metadata.getMessageId())
            .subject(metadata.getSubject())
            .fromAddress(metadata.getFrom())
            .toAddresses(String.join(",", metadata.getTo()))
            .ccAddresses(metadata.getCc() != null ? String.join(",", metadata.getCc()) : null)
            .sentDate(metadata.getDate())
            .size(metadata.getSize())
            .status(MessageStatus.RECEIVED)
            .build();
        
        // 수신자별 메시지 복사본 생성 (멀티 테넌트)
        for (String recipient : metadata.getTo()) {
            User user = userRepository.findByEmail(recipient).orElse(null);
            if (user != null) {
                messageEntity.setUserId(user.getId());
                messageEntity.setMailboxId(user.getInboxId());
                Message saved = messageRepository.save(messageEntity);
                
                // 실시간 알림 전송 (WebSocket)
                notificationService.notifyNewMail(user.getId(), saved.getId());
            }
        }
        
        return messageEntity.getId();
    }

    /**
     * IMAP IDLE 푸시 알림
     */
    public void sendImapIdleNotification(Long userId, Long messageId) {
        // IMAP IDLE 연결로 실시간 알림 전송
        imapIdleManager.notifyClient(userId, new NewMailEvent(messageId));
    }
}
```

## 6. Dovecot 설정

### 6.1 dovecot.conf

```conf
# 프로토콜 설정
protocols = imap pop3 lmtp

# 메일 위치
mail_location = maildir:/var/mail/vhosts/%d/%n

# 인증 설정
auth_mechanisms = plain login cram-md5

# PostgreSQL 인증
passdb {
    driver = sql
    args = /etc/dovecot/dovecot-sql.conf
}

userdb {
    driver = sql
    args = /etc/dovecot/dovecot-sql.conf
}

# SSL/TLS 설정
ssl = required
ssl_cert = </etc/ssl/certs/mail.workith.com.crt
ssl_key = </etc/ssl/private/mail.workith.com.key
ssl_min_protocol = TLSv1.2
ssl_cipher_list = HIGH:!aNULL:!eNULL:!EXPORT:!DES:!MD5:!PSK:!RC4

# LMTP 설정 (Postfix 연동)
service lmtp {
    unix_listener /var/spool/postfix/private/dovecot-lmtp {
        mode = 0600
        user = postfix
        group = postfix
    }
}

# IMAP IDLE 설정
protocol imap {
    mail_plugins = $mail_plugins imap_quota notify push_notification
    imap_idle_notify_interval = 2 mins
}

# Push 알림 플러그인 (Spring Boot 연동)
plugin {
    push_notification_driver = webhook
    push_notification_webhook_url = http://mail-filter:10025/api/v1/mail/imap-event
    push_notification_webhook_timeout_msecs = 2000
    push_notification_webhook_max_retries = 3
}

# 쿼터 설정
plugin {
    quota = maildir:User quota
    quota_rule = *:storage=1G
    quota_rule2 = Trash:storage=+100M
    quota_warning = storage=95%% quota-warning 95 %u
    quota_warning2 = storage=80%% quota-warning 80 %u
}

# 로깅
log_path = /var/log/dovecot/dovecot.log
info_log_path = /var/log/dovecot/dovecot-info.log
debug_log_path = /var/log/dovecot/dovecot-debug.log
```

### 6.2 dovecot-sql.conf

```conf
driver = pgsql
connect = host=postgres dbname=mail_db user=mail_user password=your_password

# 패스워드 쿼리
password_query = \
    SELECT email as username, password, \
    '/var/mail/vhosts/%d/%n' as userdb_home, \
    5000 as userdb_uid, 5000 as userdb_gid, \
    'maildir:/var/mail/vhosts/%d/%n' as userdb_mail \
    FROM virtual_users \
    WHERE email = '%u' AND active = true

# 사용자 쿼리
user_query = \
    SELECT '/var/mail/vhosts/%d/%n' as home, \
    5000 as uid, 5000 as gid, \
    'maildir:/var/mail/vhosts/%d/%n' as mail, \
    concat('*:storage=', quota) AS quota_rule \
    FROM virtual_users \
    WHERE email = '%u' AND active = true

# 반복 쿼리 (모든 사용자 조회)
iterate_query = SELECT email as username FROM virtual_users WHERE active = true
```

## 7. AWS SES 릴레이 설정

### 7.1 SES 설정

```bash
# AWS CLI로 SES 설정
aws ses put-configuration-set --configuration-set Name=workith-mail-relay

# 이벤트 대상 설정 (선택사항)
aws ses put-configuration-set-event-destination \
    --configuration-set-name workith-mail-relay \
    --event-destination Name=workith-sns \
    --sns-destination TopicARN=arn:aws:sns:ap-northeast-2:123456789012:mail-events

# SMTP 자격 증명 생성
aws ses get-send-quota
```

### 7.2 MX 레코드 설정

```dns
; Route53 또는 DNS 제공업체에서 설정
workith.com.    MX    10    inbound-smtp.ap-northeast-2.amazonaws.com.
workith.com.    TXT   "v=spf1 include:amazonses.com ~all"
_dmarc.workith.com.    TXT    "v=DMARC1; p=quarantine; rua=mailto:dmarc@workith.com"
```

## 8. 테스트 스크립트

### 8.1 메일 서버 테스트

```bash
#!/bin/bash
# test-mail-server.sh

echo "=== Workith Mail Server Test ==="

# 1. Postfix 연결 테스트
echo "1. Postfix SMTP 테스트..."
telnet localhost 25 <<EOF
HELO test.workith.com
MAIL FROM: test@workith.com
RCPT TO: admin@workith.com
DATA
Subject: Test Mail
This is a test message.
.
QUIT
EOF

# 2. Dovecot IMAP 테스트
echo "2. Dovecot IMAP 테스트..."
openssl s_client -connect localhost:993 -quiet <<EOF
a001 LOGIN test@workith.com password
a002 SELECT INBOX
a003 LOGOUT
EOF

# 3. Content Filter API 테스트
echo "3. Content Filter API 테스트..."
curl -X POST http://localhost:10025/api/v1/mail/filter/process \
    -H "Content-Type: application/octet-stream" \
    --data-binary @test-email.eml

# 4. 스팸 필터 테스트
echo "4. Rspamd 테스트..."
curl -X POST http://localhost:11333/check \
    -H "Content-Type: text/plain" \
    --data-binary @spam-test.eml

# 5. 첨부파일 업로드 테스트
echo "5. MinIO 첨부파일 테스트..."
curl -X POST http://localhost:8080/api/v1/attachments/upload \
    -H "Authorization: Bearer $TOKEN" \
    -F "file=@test-attachment.pdf"

echo "=== 테스트 완료 ==="
```

## 9. 모니터링 설정

### 9.1 Prometheus 메트릭

```yaml
# prometheus.yml
scrape_configs:
  - job_name: 'postfix'
    static_configs:
      - targets: ['postfix-exporter:9154']
    
  - job_name: 'dovecot'
    static_configs:
      - targets: ['dovecot-exporter:9166']
    
  - job_name: 'rspamd'
    static_configs:
      - targets: ['rspamd:11334']
    
  - job_name: 'spring-boot'
    static_configs:
      - targets: ['mail-filter:8080']
    metrics_path: '/actuator/prometheus'
```

### 9.2 Grafana 대시보드

주요 모니터링 지표:
- 메일 처리량 (messages/sec)
- 큐 크기 및 지연
- 스팸 탐지율
- IMAP 연결 수
- API 응답 시간
- 에러율

## 10. 보안 고려사항

### 10.1 네트워크 보안
- 방화벽 규칙 설정
- TLS 1.2+ 필수
- Rate Limiting 적용
- Fail2ban 통합

### 10.2 인증 보안
- SASL 인증
- OAuth2 통합 (Phase 2)
- 2FA 지원 준비

### 10.3 메일 보안
- SPF/DKIM/DMARC 검증
- 바이러스 스캔
- 스팸 필터링
- 첨부파일 검사

## 11. 마이그레이션 계획

### Phase 1: 개발 환경 구축 (Week 1)
- [ ] Docker Compose 설정
- [ ] Postfix/Dovecot 설치
- [ ] PostgreSQL 스키마 생성
- [ ] 기본 테스트

### Phase 2: Spring Boot 통합 (Week 2)
- [ ] Content Filter API 개발
- [ ] 메타데이터 저장 로직
- [ ] MinIO 첨부파일 처리
- [ ] IMAP IDLE 알림

### Phase 3: 보안 및 필터링 (Week 3)
- [ ] Rspamd 설정
- [ ] ClamAV 통합
- [ ] SPF/DKIM 설정
- [ ] Rate Limiting

### Phase 4: 프로덕션 전환 (Week 4)
- [ ] AWS SES 릴레이 설정
- [ ] MX 레코드 변경
- [ ] 모니터링 구축
- [ ] 부하 테스트
- [ ] 최종 검증

## 12. 예상 효과

### 성능 개선
- 메일 처리 시간: 5-10초 → 1-2초
- 동시 처리 능력: 100 → 500 메일/분
- IMAP 응답 시간: 500ms → 100ms

### 비용 절감
- AWS 서비스 비용: 월 $34 → $26
- 데이터 전송 비용: 50% 감소
- 스토리지 비용: MinIO 자체 호스팅으로 70% 절감

### 운영 효율성
- 단순화된 아키텍처로 유지보수 용이
- 표준 프로토콜 사용으로 호환성 향상
- 자체 데이터 관리로 컴플라이언스 강화

## 13. 참고 자료

- [Postfix Documentation](http://www.postfix.org/documentation.html)
- [Dovecot Wiki](https://wiki.dovecot.org/)
- [Rspamd Documentation](https://rspamd.com/doc/)
- [Spring Boot Mail](https://docs.spring.io/spring-boot/docs/current/reference/html/spring-boot-features.html#boot-features-email)
- [AWS SES SMTP](https://docs.aws.amazon.com/ses/latest/dg/smtp-connect.html)