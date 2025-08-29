# Workith Mail Server Architecture with Postfix & Dovecot

## 1. 아키텍처 개요

### 1.1 시스템 구성도

```mermaid
graph TB
    subgraph "External"
        Internet[Internet]
        DNS[DNS Server]
        Client[Mail Clients]
    end
    
    subgraph "Load Balancer & Security"
        HAProxy[HAProxy/Nginx]
        Firewall[Firewall]
    end
    
    subgraph "Mail Processing Layer"
        Postfix[Postfix MTA<br/>SMTP: 25,587,465]
        Dovecot[Dovecot<br/>IMAP: 143,993<br/>POP3: 110,995]
        
        subgraph "Security & Filtering"
            Rspamd[Rspamd<br/>Anti-spam]
            ClamAV[ClamAV<br/>Anti-virus]
            OpenDKIM[OpenDKIM<br/>DKIM Signing]
        end
    end
    
    subgraph "Application Layer"
        SpringBoot[Spring Boot<br/>Webmail API]
        WebUI[React Frontend<br/>:3001]
    end
    
    subgraph "Data Layer"
        PostgreSQL[(PostgreSQL<br/>Users & Metadata)]
        Redis[(Redis<br/>Session & Cache)]
        MinIO[(MinIO<br/>Attachments)]
        Maildir[Maildir Storage<br/>/var/mail]
    end
    
    subgraph "Monitoring"
        Prometheus[Prometheus]
        Grafana[Grafana]
        Loki[Loki<br/>Log Aggregation]
    end
    
    Internet -->|Port 25| Firewall
    Client -->|SMTP/IMAP| HAProxy
    HAProxy --> Postfix
    HAProxy --> Dovecot
    
    Postfix --> Rspamd
    Rspamd --> ClamAV
    Postfix --> OpenDKIM
    Postfix --> Dovecot
    
    Dovecot --> Maildir
    Postfix --> PostgreSQL
    Dovecot --> PostgreSQL
    
    SpringBoot --> Dovecot
    SpringBoot --> Postfix
    SpringBoot --> PostgreSQL
    SpringBoot --> Redis
    SpringBoot --> MinIO
    
    WebUI --> SpringBoot
    
    Postfix --> Loki
    Dovecot --> Loki
    SpringBoot --> Prometheus
```

### 1.2 메일 플로우

#### 발신 메일 플로우
```
1. User → Spring Boot Webmail → Postfix (submission port 587)
2. Postfix → OpenDKIM (DKIM 서명)
3. Postfix → Rspamd (발신 스캔)
4. Postfix → Internet (port 25)
5. Postfix → PostgreSQL (발신 로그 저장)
```

#### 수신 메일 플로우
```
1. Internet → Postfix (port 25)
2. Postfix → Rspamd (스팸 필터링)
3. Rspamd → ClamAV (바이러스 검사)
4. Postfix → Dovecot (LMTP)
5. Dovecot → Maildir (메일 저장)
6. Dovecot → PostgreSQL (메타데이터 저장)
7. Spring Boot → Dovecot (IMAP) → 사용자 조회
```

## 2. 컴포넌트 상세 설계

### 2.1 Postfix (MTA - Mail Transfer Agent)

#### 주요 기능
- SMTP 서버 (포트 25: MX, 587: Submission, 465: SMTPS)
- 메일 라우팅 및 큐 관리
- SASL 인증 (Dovecot SASL 연동)
- TLS/SSL 암호화
- 가상 도메인 및 사용자 지원

#### 설정 구조
```ini
# main.cf 주요 설정
# 가상 도메인 및 사용자
virtual_mailbox_domains = proxy:pgsql:/etc/postfix/pgsql-virtual-domains.cf
virtual_mailbox_maps = proxy:pgsql:/etc/postfix/pgsql-virtual-mailboxes.cf
virtual_alias_maps = proxy:pgsql:/etc/postfix/pgsql-virtual-aliases.cf

# Dovecot SASL 인증
smtpd_sasl_type = dovecot
smtpd_sasl_path = private/auth
smtpd_sasl_auth_enable = yes

# TLS 설정
smtpd_tls_cert_file = /etc/letsencrypt/live/mail.workith.com/fullchain.pem
smtpd_tls_key_file = /etc/letsencrypt/live/mail.workith.com/privkey.pem
smtpd_tls_security_level = may

# Milter 설정 (Rspamd, OpenDKIM)
milter_protocol = 6
milter_default_action = accept
smtpd_milters = inet:rspamd:11332, inet:opendkim:8891
non_smtpd_milters = $smtpd_milters

# 메일 전달
virtual_transport = lmtp:unix:private/dovecot-lmtp
```

### 2.2 Dovecot (MDA - Mail Delivery Agent)

#### 주요 기능
- IMAP/POP3 서버
- LMTP 서버 (Postfix로부터 메일 수신)
- SASL 인증 제공
- Maildir 형식 메일 저장
- 쿼터 관리

#### 설정 구조
```ini
# dovecot.conf 주요 설정
# 프로토콜
protocols = imap pop3 lmtp

# 메일 저장 위치
mail_location = maildir:/var/mail/vhosts/%d/%n

# 인증
auth_mechanisms = plain login
passdb {
  driver = sql
  args = /etc/dovecot/dovecot-sql.conf
}
userdb {
  driver = sql
  args = /etc/dovecot/dovecot-sql.conf
}

# SSL/TLS
ssl = required
ssl_cert = </etc/letsencrypt/live/mail.workith.com/fullchain.pem
ssl_key = </etc/letsencrypt/live/mail.workith.com/privkey.pem

# LMTP
service lmtp {
  unix_listener /var/spool/postfix/private/dovecot-lmtp {
    mode = 0600
    user = postfix
    group = postfix
  }
}

# SASL for Postfix
service auth {
  unix_listener /var/spool/postfix/private/auth {
    mode = 0660
    user = postfix
    group = postfix
  }
}
```

### 2.3 PostgreSQL 스키마 설계

```sql
-- 가상 도메인
CREATE TABLE virtual_domains (
    id SERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL UNIQUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 가상 사용자
CREATE TABLE virtual_users (
    id SERIAL PRIMARY KEY,
    domain_id INTEGER REFERENCES virtual_domains(id) ON DELETE CASCADE,
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL, -- bcrypt/SHA512-CRYPT
    quota BIGINT DEFAULT 1073741824, -- 1GB default
    enabled BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 가상 별칭
CREATE TABLE virtual_aliases (
    id SERIAL PRIMARY KEY,
    domain_id INTEGER REFERENCES virtual_domains(id) ON DELETE CASCADE,
    source VARCHAR(255) NOT NULL,
    destination TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 메일 메타데이터 (기존 messages 테이블 확장)
ALTER TABLE messages ADD COLUMN IF NOT EXISTS 
    message_id VARCHAR(255) UNIQUE,
    in_reply_to VARCHAR(255),
    references TEXT,
    spam_score DECIMAL(5,2),
    spam_report TEXT,
    virus_scan_result VARCHAR(50),
    dkim_verified BOOLEAN,
    spf_result VARCHAR(20),
    dmarc_result VARCHAR(20);

-- 메일박스 쿼터 추적
CREATE TABLE mailbox_quota (
    user_id INTEGER REFERENCES virtual_users(id),
    bytes_used BIGINT DEFAULT 0,
    messages_count INTEGER DEFAULT 0,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id)
);

-- 인덱스
CREATE INDEX idx_virtual_users_email ON virtual_users(email);
CREATE INDEX idx_virtual_aliases_source ON virtual_aliases(source);
CREATE INDEX idx_messages_message_id ON messages(message_id);
```

### 2.4 Rspamd (스팸 필터링)

#### 주요 기능
- 베이지안 필터링
- SPF/DKIM/DMARC 검증
- 그레이리스팅
- 레이트 리미팅
- 머신러닝 기반 스팸 탐지

#### 설정
```lua
-- local.d/worker-normal.inc
bind_socket = "*:11332";

-- local.d/worker-controller.inc
bind_socket = "*:11334";
password = "$2$encrypted$password";

-- local.d/redis.conf
servers = "redis:6379";

-- local.d/classifier-bayes.conf
backend = "redis";
autolearn = true;
```

### 2.5 ClamAV (바이러스 검사)

#### 설정
```ini
# clamd.conf
TCPSocket 3310
TCPAddr clamav
StreamMaxLength 25M
MaxThreads 4
MaxDirectoryRecursion 20
```

### 2.6 OpenDKIM (DKIM 서명)

#### 설정
```ini
# opendkim.conf
Domain                  workith.com
KeyFile                 /etc/opendkim/keys/workith.com/default.private
Selector                default
Socket                  inet:8891@0.0.0.0
PidFile                 /var/run/opendkim/opendkim.pid
Mode                    sv
SubDomains              yes
```

## 3. Docker Compose 구성

```yaml
version: '3.8'

services:
  # 기존 서비스들
  postgres:
    image: postgres:15-alpine
    environment:
      POSTGRES_DB: mail_db
      POSTGRES_USER: mail_user
      POSTGRES_PASSWORD: ${DB_PASSWORD}
    volumes:
      - postgres_data:/var/lib/postgresql/data
      - ./sql/mail-schema.sql:/docker-entrypoint-initdb.d/01-schema.sql
    networks:
      - mailnet

  redis:
    image: redis:7-alpine
    command: redis-server --appendonly yes
    volumes:
      - redis_data:/data
    networks:
      - mailnet

  minio:
    image: minio/minio:latest
    command: server /data --console-address ":9001"
    environment:
      MINIO_ROOT_USER: ${MINIO_ROOT_USER}
      MINIO_ROOT_PASSWORD: ${MINIO_ROOT_PASSWORD}
    volumes:
      - minio_data:/data
    ports:
      - "9000:9000"
      - "9001:9001"
    networks:
      - mailnet

  # Postfix MTA
  postfix:
    build: ./docker/postfix
    hostname: mail.workith.com
    volumes:
      - ./config/postfix:/etc/postfix:ro
      - ./config/letsencrypt:/etc/letsencrypt:ro
      - postfix_queue:/var/spool/postfix
      - mail_data:/var/mail
    ports:
      - "25:25"
      - "587:587"
      - "465:465"
    environment:
      - MAIL_DOMAIN=workith.com
      - DB_HOST=postgres
      - DB_NAME=mail_db
      - DB_USER=mail_user
      - DB_PASSWORD=${DB_PASSWORD}
    depends_on:
      - postgres
      - dovecot
      - rspamd
      - opendkim
    networks:
      - mailnet

  # Dovecot IMAP/POP3
  dovecot:
    build: ./docker/dovecot
    volumes:
      - ./config/dovecot:/etc/dovecot:ro
      - ./config/letsencrypt:/etc/letsencrypt:ro
      - mail_data:/var/mail
      - dovecot_data:/var/lib/dovecot
    ports:
      - "143:143"
      - "993:993"
      - "110:110"
      - "995:995"
    environment:
      - MAIL_DOMAIN=workith.com
      - DB_HOST=postgres
      - DB_NAME=mail_db
      - DB_USER=mail_user
      - DB_PASSWORD=${DB_PASSWORD}
    depends_on:
      - postgres
    networks:
      - mailnet

  # Rspamd 스팸 필터
  rspamd:
    image: maxking/docker-rspamd:latest
    volumes:
      - ./config/rspamd:/etc/rspamd/local.d:ro
      - rspamd_data:/var/lib/rspamd
    ports:
      - "11334:11334" # Web UI
    environment:
      - REDIS_HOST=redis
    depends_on:
      - redis
      - clamav
    networks:
      - mailnet

  # ClamAV 바이러스 스캐너
  clamav:
    image: clamav/clamav:latest
    volumes:
      - clamav_data:/var/lib/clamav
    networks:
      - mailnet

  # OpenDKIM
  opendkim:
    build: ./docker/opendkim
    volumes:
      - ./config/opendkim:/etc/opendkim:ro
      - opendkim_keys:/etc/opendkim/keys
    networks:
      - mailnet

  # Spring Boot Application
  spring-app:
    build: .
    ports:
      - "8080:8080"
    environment:
      - SPRING_PROFILES_ACTIVE=docker
      - DB_HOST=postgres
      - DB_NAME=mail_db
      - DB_USER=mail_user
      - DB_PASSWORD=${DB_PASSWORD}
      - REDIS_HOST=redis
      - MINIO_ENDPOINT=http://minio:9000
      - MINIO_ACCESS_KEY=${MINIO_ROOT_USER}
      - MINIO_SECRET_KEY=${MINIO_ROOT_PASSWORD}
      - MAIL_HOST=postfix
      - MAIL_PORT=587
      - IMAP_HOST=dovecot
      - IMAP_PORT=143
    depends_on:
      - postgres
      - redis
      - minio
      - postfix
      - dovecot
    networks:
      - mailnet

  # React Frontend
  frontend:
    build: ./frontend
    ports:
      - "3001:3001"
    environment:
      - REACT_APP_API_URL=http://localhost:8080/api/v1
    depends_on:
      - spring-app
    networks:
      - mailnet

  # Prometheus
  prometheus:
    image: prom/prometheus:latest
    volumes:
      - ./config/prometheus:/etc/prometheus:ro
      - prometheus_data:/prometheus
    ports:
      - "9090:9090"
    command:
      - '--config.file=/etc/prometheus/prometheus.yml'
      - '--storage.tsdb.path=/prometheus'
    networks:
      - mailnet

  # Grafana
  grafana:
    image: grafana/grafana:latest
    volumes:
      - grafana_data:/var/lib/grafana
      - ./config/grafana/dashboards:/etc/grafana/provisioning/dashboards:ro
    ports:
      - "3000:3000"
    environment:
      - GF_SECURITY_ADMIN_PASSWORD=${GRAFANA_PASSWORD}
    depends_on:
      - prometheus
    networks:
      - mailnet

  # Loki for log aggregation
  loki:
    image: grafana/loki:latest
    volumes:
      - ./config/loki:/etc/loki:ro
      - loki_data:/loki
    ports:
      - "3100:3100"
    command: -config.file=/etc/loki/loki-config.yml
    networks:
      - mailnet

  # Promtail for log shipping
  promtail:
    image: grafana/promtail:latest
    volumes:
      - ./config/promtail:/etc/promtail:ro
      - /var/log:/var/log:ro
      - postfix_queue:/var/spool/postfix:ro
    command: -config.file=/etc/promtail/promtail-config.yml
    depends_on:
      - loki
    networks:
      - mailnet

volumes:
  postgres_data:
  redis_data:
  minio_data:
  mail_data:
  postfix_queue:
  dovecot_data:
  rspamd_data:
  clamav_data:
  opendkim_keys:
  prometheus_data:
  grafana_data:
  loki_data:

networks:
  mailnet:
    driver: bridge
```

## 4. Spring Boot 통합

### 4.1 Mail Service 구현

```java
@Service
@Slf4j
public class MailServerService {
    
    @Value("${mail.imap.host}")
    private String imapHost;
    
    @Value("${mail.imap.port}")
    private int imapPort;
    
    @Autowired
    private JavaMailSender mailSender;
    
    @Autowired
    private MessageRepository messageRepository;
    
    /**
     * IMAP을 통한 메일 수신
     */
    public List<Message> fetchEmails(String username, String password) {
        Properties props = new Properties();
        props.put("mail.imap.host", imapHost);
        props.put("mail.imap.port", imapPort);
        props.put("mail.imap.ssl.enable", "false");
        props.put("mail.imap.starttls.enable", "true");
        
        Session session = Session.getInstance(props);
        
        try (Store store = session.getStore("imap")) {
            store.connect(username, password);
            
            Folder inbox = store.getFolder("INBOX");
            inbox.open(Folder.READ_WRITE);
            
            Message[] messages = inbox.getMessages();
            
            // 메시지를 DB에 동기화
            for (Message message : messages) {
                syncMessageToDatabase(message);
            }
            
            inbox.close(false);
            
            return Arrays.asList(messages);
        } catch (Exception e) {
            log.error("Failed to fetch emails", e);
            throw new MailException("Failed to fetch emails", e);
        }
    }
    
    /**
     * SMTP를 통한 메일 발송
     */
    public void sendEmail(MailDto mailDto) {
        MimeMessage message = mailSender.createMimeMessage();
        
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(mailDto.getFrom());
            helper.setTo(mailDto.getTo());
            helper.setSubject(mailDto.getSubject());
            helper.setText(mailDto.getContent(), mailDto.isHtml());
            
            // 첨부파일 처리
            for (AttachmentDto attachment : mailDto.getAttachments()) {
                helper.addAttachment(
                    attachment.getFileName(),
                    new ByteArrayResource(attachment.getData())
                );
            }
            
            mailSender.send(message);
            
            // 발송 기록 저장
            saveOutgoingMessage(mailDto);
            
        } catch (MessagingException e) {
            log.error("Failed to send email", e);
            throw new MailException("Failed to send email", e);
        }
    }
    
    /**
     * IMAP IDLE을 통한 실시간 메일 수신
     */
    @Async
    public void startImapIdleListener(String username, String password) {
        Properties props = new Properties();
        props.put("mail.imap.host", imapHost);
        props.put("mail.imap.port", imapPort);
        props.put("mail.imaps.ssl.enable", "true");
        
        try {
            Session session = Session.getInstance(props);
            IMAPStore store = (IMAPStore) session.getStore("imaps");
            store.connect(username, password);
            
            IMAPFolder inbox = (IMAPFolder) store.getFolder("INBOX");
            inbox.open(Folder.READ_WRITE);
            
            // IDLE 명령 지원 확인
            if (inbox.hasCapability("IDLE")) {
                inbox.addMessageCountListener(new MessageCountAdapter() {
                    @Override
                    public void messagesAdded(MessageCountEvent event) {
                        Message[] messages = event.getMessages();
                        for (Message message : messages) {
                            handleNewMessage(message);
                        }
                    }
                });
                
                // IDLE 루프 시작
                while (!Thread.interrupted()) {
                    inbox.idle();
                }
            }
        } catch (Exception e) {
            log.error("IMAP IDLE listener error", e);
        }
    }
    
    /**
     * 새 메일 처리
     */
    private void handleNewMessage(Message message) {
        try {
            // 스팸 점수 확인
            String[] spamHeaders = message.getHeader("X-Spam-Score");
            if (spamHeaders != null && spamHeaders.length > 0) {
                double spamScore = Double.parseDouble(spamHeaders[0]);
                if (spamScore > 5.0) {
                    // 스팸 폴더로 이동
                    moveToSpamFolder(message);
                    return;
                }
            }
            
            // DB에 저장
            syncMessageToDatabase(message);
            
            // 웹소켓을 통한 실시간 알림
            notifyNewMessage(message);
            
        } catch (Exception e) {
            log.error("Failed to handle new message", e);
        }
    }
}
```

### 4.2 WebSocket 실시간 알림

```java
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {
    
    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.enableSimpleBroker("/topic");
        config.setApplicationDestinationPrefixes("/app");
    }
    
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOrigins("*")
                .withSockJS();
    }
}

@Controller
public class MailNotificationController {
    
    @Autowired
    private SimpMessagingTemplate messagingTemplate;
    
    public void notifyNewMail(String username, MailNotification notification) {
        messagingTemplate.convertAndSendToUser(
            username, 
            "/topic/new-mail", 
            notification
        );
    }
}
```

## 5. 보안 설정

### 5.1 DNS 설정

```dns
; SPF 레코드
workith.com.        IN TXT "v=spf1 mx a ip4:43.200.102.221 ~all"

; DKIM 레코드
default._domainkey  IN TXT "v=DKIM1; k=rsa; p=MIGfMA0GCS..."

; DMARC 레코드
_dmarc              IN TXT "v=DMARC1; p=quarantine; rua=mailto:dmarc@workith.com"

; MX 레코드
workith.com.        IN MX 10 mail.workith.com.

; A 레코드
mail                IN A    43.200.102.221
```

### 5.2 방화벽 규칙

```bash
# 메일 서버 포트 개방
sudo ufw allow 25/tcp   # SMTP
sudo ufw allow 587/tcp  # Submission
sudo ufw allow 465/tcp  # SMTPS
sudo ufw allow 143/tcp  # IMAP
sudo ufw allow 993/tcp  # IMAPS
sudo ufw allow 110/tcp  # POP3
sudo ufw allow 995/tcp  # POP3S

# 레이트 리미팅
sudo iptables -A INPUT -p tcp --dport 25 -m state --state NEW -m recent --set
sudo iptables -A INPUT -p tcp --dport 25 -m state --state NEW -m recent --update --seconds 60 --hitcount 4 -j DROP
```

### 5.3 TLS/SSL 인증서 갱신

```bash
#!/bin/bash
# certbot-renew.sh
certbot renew --quiet --post-hook "docker-compose restart postfix dovecot"
```

## 6. 모니터링 대시보드

### 6.1 Prometheus 메트릭

```yaml
# prometheus.yml
global:
  scrape_interval: 15s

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
    metrics_path: '/actuator/prometheus'
    static_configs:
      - targets: ['spring-app:8080']
```

### 6.2 주요 모니터링 지표

- **Postfix 메트릭**
  - 큐 크기
  - 발송 성공/실패율
  - 연결 수
  - 메시지 처리 시간

- **Dovecot 메트릭**
  - 활성 IMAP/POP3 연결
  - 인증 성공/실패
  - 메일박스 크기
  - 디스크 사용량

- **Rspamd 메트릭**
  - 스팸 탐지율
  - 처리 시간
  - 학습된 메시지 수
  - False positive/negative 비율

## 7. 백업 및 복구 전략

### 7.1 백업 대상

```bash
#!/bin/bash
# backup.sh

# 1. Maildir 백업
rsync -avz /var/mail/ /backup/maildir/

# 2. PostgreSQL 백업
pg_dump -h postgres -U mail_user mail_db > /backup/db/mail_db_$(date +%Y%m%d).sql

# 3. 설정 파일 백업
tar -czf /backup/config/mail_config_$(date +%Y%m%d).tar.gz \
    /etc/postfix \
    /etc/dovecot \
    /etc/rspamd

# 4. MinIO 백업 (S3 sync)
mc mirror minio/mail-attachments /backup/minio/
```

### 7.2 복구 절차

```bash
# 1. 서비스 중지
docker-compose down

# 2. 데이터 복원
rsync -avz /backup/maildir/ /var/mail/
psql -h postgres -U mail_user mail_db < /backup/db/mail_db_latest.sql

# 3. 설정 복원
tar -xzf /backup/config/mail_config_latest.tar.gz -C /

# 4. 서비스 재시작
docker-compose up -d
```

## 8. 성능 최적화

### 8.1 Postfix 튜닝

```ini
# main.cf 성능 설정
# 동시 연결 수
smtpd_client_connection_count_limit = 50
smtpd_client_connection_rate_limit = 100

# 프로세스 수
default_process_limit = 100
qmgr_message_active_limit = 20000
qmgr_message_recipient_limit = 20000

# 메시지 크기
message_size_limit = 52428800  # 50MB
mailbox_size_limit = 1073741824 # 1GB
```

### 8.2 Dovecot 튜닝

```ini
# 연결 풀
service imap {
  process_limit = 1024
  process_min_avail = 10
  service_count = 100
}

# 캐싱
mail_cache_min_mail_count = 10
mailbox_list_index = yes

# 인덱싱
mail_fsync = optimized
mail_nfs_storage = no
mail_nfs_index = no
```

### 8.3 PostgreSQL 튜닝

```sql
-- postgresql.conf
shared_buffers = 256MB
effective_cache_size = 1GB
maintenance_work_mem = 64MB
work_mem = 4MB
max_connections = 200

-- 인덱스 최적화
CREATE INDEX CONCURRENTLY idx_messages_user_date 
ON messages(user_id, created_at DESC);

CREATE INDEX CONCURRENTLY idx_messages_folder_unread 
ON messages(folder_id, is_read) 
WHERE is_read = false;
```

## 9. 트러블슈팅 가이드

### 9.1 일반적인 문제 해결

```bash
# Postfix 큐 확인
docker exec postfix postqueue -p

# 큐 플러시
docker exec postfix postqueue -f

# 특정 메시지 삭제
docker exec postfix postsuper -d MESSAGE_ID

# Dovecot 로그 확인
docker logs dovecot --tail 100 -f

# 메일박스 복구
docker exec dovecot doveadm force-resync -u user@workith.com INBOX

# Rspamd 학습
docker exec rspamd rspamc learn_spam < spam_message.eml
docker exec rspamd rspamc learn_ham < ham_message.eml
```

### 9.2 성능 문제 진단

```bash
# Postfix 성능 통계
docker exec postfix postfix status

# Dovecot 성능 통계
docker exec dovecot doveadm stats dump

# 느린 쿼리 확인
docker exec postgres psql -U mail_user -d mail_db -c \
  "SELECT * FROM pg_stat_statements ORDER BY total_time DESC LIMIT 10;"
```

## 10. 프로덕션 체크리스트

### 배포 전 확인사항

- [ ] DNS 레코드 설정 (MX, SPF, DKIM, DMARC)
- [ ] SSL/TLS 인증서 설치 및 자동 갱신
- [ ] 방화벽 규칙 설정
- [ ] 백업 스크립트 및 크론잡 설정
- [ ] 모니터링 대시보드 구성
- [ ] 로그 수집 및 분석 시스템
- [ ] 레이트 리미팅 설정
- [ ] 스팸 필터 규칙 조정
- [ ] 메일 큐 모니터링 알림
- [ ] 디스크 공간 모니터링
- [ ] 보안 감사 로깅
- [ ] 재해 복구 계획 문서화

### 성능 목표

- 초당 100개 메일 처리
- 10,000 동시 IMAP 연결 지원
- 99.9% 가용성
- 평균 메일 전달 시간 < 5초
- 스팸 탐지 정확도 > 95%

## 11. 마이그레이션 전략

### 11.1 기존 시스템에서 마이그레이션

```bash
# 1. 기존 메일 데이터 내보내기
imapsync \
  --host1 old.mail.server \
  --user1 user@domain.com \
  --password1 oldpass \
  --host2 mail.workith.com \
  --user2 user@workith.com \
  --password2 newpass

# 2. 사용자 계정 마이그레이션
python migrate_users.py --source old_db --target postgres

# 3. DNS 전환 (TTL 단축 후)
# MX 레코드를 새 서버로 점진적 전환
```

### 11.2 무중단 전환

1. 새 서버 병렬 운영
2. 일부 사용자 파일럿 테스트
3. 트래픽 점진적 전환 (가중치 조정)
4. 전체 전환 및 구 서버 폐기

---

이 아키텍처는 Workith Mail이 실제 엔터프라이즈 메일 서버로 동작할 수 있도록 설계되었습니다. 각 컴포넌트는 독립적으로 스케일링 가능하며, 고가용성과 보안을 고려한 설계입니다.