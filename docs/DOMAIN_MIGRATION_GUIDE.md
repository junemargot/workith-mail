# 도메인 마이그레이션 가이드: workith.com → wrkth.in

## 📋 목차
1. [마이그레이션 개요](#마이그레이션-개요)
2. [변경 사항 요약](#변경-사항-요약)
3. [DNS 설정](#dns-설정)
4. [코드 변경 사항](#코드-변경-사항)
5. [SSL 인증서](#ssl-인증서)
6. [검증 및 테스트](#검증-및-테스트)
7. [체크리스트](#체크리스트)

---

## 마이그레이션 개요

### 배경
- **기존 도메인**: workith.com
- **신규 도메인**: wrkth.in
- **변경 일자**: 2025년 8월 28일
- **변경 이유**: 도메인 간소화 및 브랜드 리뉴얼

### 영향 범위
- ✅ AWS SES 메일 설정
- ✅ DNS 레코드 (Route53)
- ✅ SSL 인증서 (Let's Encrypt)
- ✅ 애플리케이션 코드 (Java, YAML)
- ✅ Docker 설정 파일
- ✅ 배포 스크립트

---

## 변경 사항 요약

### 도메인 매핑
| 용도 | 기존 (workith.com) | 신규 (wrkth.in) |
|-----|-------------------|-----------------|
| 메인 도메인 | workith.com | wrkth.in |
| 개발 서버 | dev.workith.com | dev.wrkth.in |
| 메일 서버 | mail.workith.com | mail.wrkth.in |
| WWW | www.workith.com | www.wrkth.in |
| 기본 이메일 | admin@workith.com | admin@wrkth.in |
| 발신 이메일 | noreply@workith.com | noreply@wrkth.in |

---

## DNS 설정

### 1. Route53 호스팅 존 생성

```bash
# AWS CLI로 호스팅 존 확인
aws route53 list-hosted-zones --query "HostedZones[?Name=='wrkth.in.']"

# 호스팅 존 ID
HOSTED_ZONE_ID=Z02601601M44136GMXOVK
```

### 2. DNS 레코드 설정

#### A 레코드 생성
```json
{
  "Changes": [{
    "Action": "UPSERT",
    "ResourceRecordSet": {
      "Name": "wrkth.in",
      "Type": "A",
      "TTL": 300,
      "ResourceRecords": [{"Value": "43.200.102.221"}]
    }
  }, {
    "Action": "UPSERT",
    "ResourceRecordSet": {
      "Name": "dev.wrkth.in",
      "Type": "A",
      "TTL": 300,
      "ResourceRecords": [{"Value": "43.200.102.221"}]
    }
  }]
}
```

#### MX 레코드 설정
```bash
# AWS SES 수신용 MX 레코드
wrkth.in  MX  10  inbound-smtp.ap-northeast-2.amazonaws.com
```

#### SPF, DKIM, DMARC 설정
```bash
# SPF
wrkth.in  TXT  "v=spf1 include:amazonses.com ~all"

# DMARC
_dmarc.wrkth.in  TXT  "v=DMARC1; p=quarantine; rua=mailto:admin@wrkth.in"

# DKIM (3개의 CNAME 레코드)
*.dkim.amazonses.com
```

### 3. DNS 레코드 적용

```bash
# Route53 레코드 적용
aws route53 change-resource-record-sets \
    --hosted-zone-id Z02601601M44136GMXOVK \
    --change-batch file://route53-wrkth-dns-records.json
```

---

## 코드 변경 사항

### 1. Java 코드 변경

#### 변경된 파일 목록
```
backend/src/main/java/com/workith/mail/
├── service/
│   ├── EmailService.java
│   ├── UserService.java
│   └── MailReceptionService.java
├── config/
│   └── MailReceptionConfig.java
├── controller/
│   └── AttachmentController.java
└── mailserver/
    ├── filter/ContentFilterController.java
    ├── service/SmtpMailServerService.java
    └── config/SmtpProperties.java
```

#### 주요 변경 예시
```java
// 이전
private static final String DEFAULT_DOMAIN = "workith.com";
private static final String DEFAULT_FROM = "noreply@workith.com";

// 이후
private static final String DEFAULT_DOMAIN = "wrkth.in";
private static final String DEFAULT_FROM = "noreply@wrkth.in";
```

### 2. 설정 파일 변경

#### application.yml
```yaml
# 이전
mail:
  default-from-email: noreply@workith.com

# 이후
mail:
  default-from-email: noreply@wrkth.in
```

#### application-aws-dev.yml
```yaml
# 이전
app:
  cors:
    allowed-origins: "https://dev.workith.com"
mail:
  server:
    domain: workith.com
    hostname: mail.workith.com

# 이후
app:
  cors:
    allowed-origins: "https://dev.wrkth.in"
mail:
  server:
    domain: wrkth.in
    hostname: mail.wrkth.in
```

### 3. Docker 및 스크립트 변경

#### docker-compose.aws-dev.yml
```yaml
environment:
  MAIL_DOMAIN: wrkth.in  # 변경
  MAIL_HOSTNAME: mail.wrkth.in  # 변경
```

#### 배포 스크립트
```bash
# 모든 스크립트에서 도메인 변경
sed -i 's/workith\.com/wrkth.in/g' scripts/*.sh
```

### 4. SQL 스키마 변경

```sql
-- 가상 도메인 테이블 업데이트
UPDATE virtual_domains 
SET name = 'wrkth.in' 
WHERE name = 'workith.com';

-- 가상 사용자 이메일 업데이트
UPDATE virtual_users 
SET email = REPLACE(email, '@workith.com', '@wrkth.in');

-- 별칭 업데이트
UPDATE virtual_aliases 
SET source = REPLACE(source, '@workith.com', '@wrkth.in'),
    destination = REPLACE(destination, '@workith.com', '@wrkth.in');
```

---

## SSL 인증서

### 1. Let's Encrypt 인증서 발급

```bash
# 인증서 발급 명령
sudo certbot certonly \
    --webroot \
    --webroot-path /var/www/certbot \
    --non-interactive \
    --agree-tos \
    --email admin@wrkth.in \
    --domains dev.wrkth.in,wrkth.in,www.wrkth.in,mail.wrkth.in
```

### 2. 인증서 위치
- **인증서 경로**: `/etc/letsencrypt/live/dev.wrkth.in/`
- **파일 구조**:
  ```
  /etc/letsencrypt/live/dev.wrkth.in/
  ├── cert.pem       # 인증서
  ├── chain.pem      # 중간 인증서
  ├── fullchain.pem  # 전체 체인
  └── privkey.pem    # 개인 키
  ```

### 3. Nginx 설정
```nginx
server {
    listen 443 ssl http2;
    server_name dev.wrkth.in;
    
    ssl_certificate /etc/letsencrypt/live/dev.wrkth.in/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/dev.wrkth.in/privkey.pem;
}
```

### 4. 자동 갱신 설정
```bash
# Cron job 추가
0 0,12 * * * certbot renew --quiet --post-hook 'docker-compose restart nginx'
```

---

## 검증 및 테스트

### 1. DNS 검증

```bash
# A 레코드 확인
dig dev.wrkth.in +short
# 예상 출력: 43.200.102.221

# MX 레코드 확인
dig MX wrkth.in +short
# 예상 출력: 10 inbound-smtp.ap-northeast-2.amazonaws.com

# SPF 레코드 확인
dig TXT wrkth.in | grep spf
# 예상 출력: "v=spf1 include:amazonses.com ~all"

# DMARC 레코드 확인
dig TXT _dmarc.wrkth.in +short
```

### 2. AWS SES 검증

```bash
# 도메인 검증 상태 확인
aws ses get-identity-verification-attributes \
    --identities wrkth.in \
    --region ap-northeast-2

# DKIM 검증 상태 확인
aws ses get-identity-notification-attributes \
    --identities wrkth.in \
    --region ap-northeast-2
```

### 3. SSL 인증서 검증

```bash
# SSL 인증서 확인
openssl s_client -connect dev.wrkth.in:443 -servername dev.wrkth.in

# 인증서 정보 확인
curl -I https://dev.wrkth.in

# 인증서 만료일 확인
echo | openssl s_client -servername dev.wrkth.in -connect dev.wrkth.in:443 2>/dev/null | openssl x509 -noout -dates
```

### 4. 메일 발송 테스트

```bash
# AWS SES를 통한 발송 테스트
aws ses send-email \
    --from noreply@wrkth.in \
    --to test@example.com \
    --subject "도메인 변경 테스트" \
    --text "wrkth.in 도메인에서 발송된 테스트 메일입니다." \
    --region ap-northeast-2
```

### 5. 애플리케이션 테스트

```bash
# API 엔드포인트 테스트
curl https://dev.wrkth.in/actuator/health

# OAuth 로그인 테스트
# 브라우저에서 접속: https://dev.wrkth.in
# Google OAuth 로그인 시도

# Swagger UI 접속
# https://dev.wrkth.in/swagger-ui.html
```

---

## 체크리스트

### 사전 준비
- [ ] wrkth.in 도메인 등록 완료
- [ ] Route53 호스팅 존 생성
- [ ] AWS SES 도메인 검증 요청

### DNS 설정
- [x] A 레코드 설정 (wrkth.in, dev, www, mail)
- [x] MX 레코드 설정
- [x] SPF TXT 레코드 설정
- [x] DKIM CNAME 레코드 설정
- [x] DMARC TXT 레코드 설정
- [x] DNS 전파 확인 (최대 48시간)

### 코드 변경
- [x] Java 소스 코드 도메인 변경
- [x] YAML 설정 파일 도메인 변경
- [x] Docker Compose 파일 업데이트
- [x] 배포 스크립트 업데이트
- [x] SQL 스키마 파일 업데이트

### SSL 인증서
- [x] Let's Encrypt 인증서 발급
- [x] Nginx 설정 업데이트
- [x] 자동 갱신 설정

### 테스트
- [x] DNS 레코드 검증
- [x] SES 도메인 검증 확인
- [x] SSL 인증서 작동 확인
- [x] 메일 발송 테스트
- [ ] 메일 수신 테스트
- [ ] OAuth 로그인 테스트
- [ ] 전체 기능 테스트

### 배포
- [x] 개발 서버 배포
- [ ] 스테이징 환경 테스트
- [ ] 프로덕션 배포
- [ ] 모니터링 설정

### 사후 작업
- [ ] 기존 workith.com 리다이렉션 설정
- [ ] 문서 업데이트
- [ ] 팀 공지
- [ ] Google OAuth 콜백 URL 업데이트

---

## 롤백 계획

### 긴급 롤백 절차
1. DNS 레코드를 이전 도메인으로 복구
2. 애플리케이션 설정 파일 복구
3. SSL 인증서 교체 (이전 인증서 사용)
4. 서비스 재시작

### 롤백 스크립트
```bash
#!/bin/bash
# 롤백 스크립트 위치: scripts/rollback-domain.sh

# DNS 레코드 복구
aws route53 change-resource-record-sets \
    --hosted-zone-id [OLD_ZONE_ID] \
    --change-batch file://rollback-dns.json

# 설정 파일 복구
git checkout HEAD~1 -- backend/src/main/resources/application*.yml
git checkout HEAD~1 -- .env.aws-dev

# Docker 재배포
docker-compose -f docker-compose.aws-dev.yml down
docker-compose -f docker-compose.aws-dev.yml up -d
```

---

## 참고 자료

### 관련 파일
- `/aws-config/route53-wrkth-dns-records.json` - DNS 레코드 설정
- `/aws-config/route53-wrkth-a-records.json` - A 레코드 설정
- `/scripts/test-wrkth-domain.sh` - 도메인 테스트 스크립트
- `/scripts/deploy-aws-dev.sh` - 배포 스크립트

### AWS 리소스
- **Route53 호스팅 존 ID**: Z02601601M44136GMXOVK
- **EC2 인스턴스 ID**: i-08379bd94005f2b90
- **ECR 레포지토리**: 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com

### 외부 링크
- [AWS SES 도메인 검증](https://docs.aws.amazon.com/ses/latest/dg/verify-domains.html)
- [Route53 DNS 설정](https://docs.aws.amazon.com/route53/latest/developerguide/)
- [Let's Encrypt 인증서](https://letsencrypt.org/docs/)

---

*문서 작성일: 2025년 8월 28일*
*작성자: Workith Mail Team*
*버전: 1.0.0*