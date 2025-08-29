# Workith Mail Server DNS 설정 가이드

## 개요
실제 메일 서버를 운영하기 위해서는 DNS에 SPF, DKIM, DMARC 레코드를 설정해야 합니다.
이 문서는 workith.com 도메인에 대한 DNS 설정 방법을 안내합니다.

## 필수 DNS 레코드

### 1. MX 레코드 (메일 교환 레코드)
```
workith.com.    IN  MX  10  mail.workith.com.
```

### 2. A 레코드 (메일 서버 IP)
```
mail.workith.com.    IN  A  43.200.102.221
```

### 3. SPF 레코드 (발신자 정책 프레임워크)
SPF는 어떤 IP 주소에서 도메인을 대신하여 이메일을 보낼 수 있는지 지정합니다.

```
workith.com.    IN  TXT  "v=spf1 ip4:43.200.102.221 mx a ~all"
```

**SPF 레코드 설명:**
- `v=spf1`: SPF 버전
- `ip4:43.200.102.221`: 허용된 IP 주소
- `mx`: MX 레코드에 지정된 서버 허용
- `a`: A 레코드에 지정된 서버 허용
- `~all`: 소프트 실패 (다른 IP는 경고만)
  - `-all`: 하드 실패 (다른 IP는 거부) - 운영 환경 권장

### 4. DKIM 레코드 (도메인키 식별 메일)
먼저 DKIM 키를 생성해야 합니다:

```bash
# DKIM 키 생성 (서버에서 실행)
cd /etc/opendkim/keys/workith.com
opendkim-genkey -s mail -d workith.com
chown opendkim:opendkim mail.private
chmod 600 mail.private
```

생성된 `mail.txt` 파일의 내용을 DNS에 추가:

```
mail._domainkey.workith.com.    IN  TXT  "v=DKIM1; k=rsa; p=MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQC..."
```

### 5. DMARC 레코드 (도메인 기반 메시지 인증)
DMARC는 SPF와 DKIM 검증 실패 시 처리 방법을 지정합니다.

**개발/테스트 단계 (모니터링만):**
```
_dmarc.workith.com.    IN  TXT  "v=DMARC1; p=none; rua=mailto:dmarc-reports@workith.com; ruf=mailto:dmarc-forensics@workith.com; fo=1"
```

**운영 단계 (격리):**
```
_dmarc.workith.com.    IN  TXT  "v=DMARC1; p=quarantine; pct=100; rua=mailto:dmarc-reports@workith.com; ruf=mailto:dmarc-forensics@workith.com; fo=1"
```

**최종 운영 (거부):**
```
_dmarc.workith.com.    IN  TXT  "v=DMARC1; p=reject; pct=100; rua=mailto:dmarc-reports@workith.com; ruf=mailto:dmarc-forensics@workith.com; fo=1; adkim=s; aspf=s"
```

**DMARC 레코드 설명:**
- `v=DMARC1`: DMARC 버전
- `p=none/quarantine/reject`: 정책 (모니터/격리/거부)
- `pct=100`: 정책 적용 비율
- `rua`: 집계 보고서 수신 주소
- `ruf`: 포렌식 보고서 수신 주소
- `fo=1`: 실패 보고 옵션
- `adkim=s`: DKIM 정렬 모드 (s=엄격, r=완화)
- `aspf=s`: SPF 정렬 모드 (s=엄격, r=완화)

### 6. PTR 레코드 (역방향 DNS)
ISP 또는 호스팅 제공업체에 요청해야 합니다:

```
221.102.200.43.in-addr.arpa.    IN  PTR  mail.workith.com.
```

### 7. 추가 보안 레코드

**TLSA 레코드 (DANE - DNS 기반 인증):**
```
_25._tcp.mail.workith.com.    IN  TLSA  3 1 1 [SHA256 해시]
_587._tcp.mail.workith.com.   IN  TLSA  3 1 1 [SHA256 해시]
_465._tcp.mail.workith.com.   IN  TLSA  3 1 1 [SHA256 해시]
```

**CAA 레코드 (인증서 발급 권한):**
```
workith.com.    IN  CAA  0 issue "letsencrypt.org"
workith.com.    IN  CAA  0 issuewild "letsencrypt.org"
```

## DNS 설정 검증 도구

### 1. SPF 검증
```bash
dig txt workith.com
nslookup -type=txt workith.com
```

### 2. DKIM 검증
```bash
dig txt mail._domainkey.workith.com
opendkim-testkey -d workith.com -s mail -vvv
```

### 3. DMARC 검증
```bash
dig txt _dmarc.workith.com
```

### 4. MX 레코드 검증
```bash
dig mx workith.com
nslookup -type=mx workith.com
```

### 5. 온라인 검증 도구
- [MXToolbox](https://mxtoolbox.com/SuperTool.aspx)
- [Google Admin Toolbox](https://toolbox.googleapps.com/apps/checkmx/)
- [DMARC Analyzer](https://www.dmarcanalyzer.com/dmarc/dmarc-checker/)
- [SPF Record Check](https://www.spf-record.com/check)

## 메일 서버 테스트

### 1. 메일 전송 테스트
```bash
# 로컬에서 테스트 메일 전송
echo "Test email" | mail -s "Test Subject" test@example.com

# Telnet으로 SMTP 테스트
telnet mail.workith.com 25
EHLO test.com
MAIL FROM: <test@workith.com>
RCPT TO: <recipient@example.com>
DATA
Subject: Test Email
Test message body
.
QUIT
```

### 2. 메일 수신 테스트
```bash
# IMAP 연결 테스트
telnet mail.workith.com 143
a LOGIN username@workith.com password
a SELECT INBOX
a LOGOUT

# OpenSSL로 IMAPS 테스트
openssl s_client -connect mail.workith.com:993
```

### 3. 메일 서버 점수 확인
[Mail-Tester](https://www.mail-tester.com/)에 테스트 메일을 보내서 설정 점수를 확인합니다.

## 트러블슈팅

### SPF 실패
- SPF 레코드가 올바르게 설정되었는지 확인
- 발송 IP가 SPF 레코드에 포함되어 있는지 확인
- SPF 레코드 길이가 255자를 초과하지 않는지 확인

### DKIM 실패
- DKIM 키가 올바르게 생성되었는지 확인
- DNS의 DKIM 레코드가 정확한지 확인
- OpenDKIM 서비스가 실행 중인지 확인
- Postfix가 OpenDKIM과 연동되어 있는지 확인

### DMARC 실패
- SPF와 DKIM이 모두 올바르게 설정되었는지 확인
- DMARC 정책이 너무 엄격하지 않은지 확인 (처음에는 p=none으로 시작)
- 정렬 모드(alignment)가 올바른지 확인

### 메일이 스팸으로 분류되는 경우
1. SPF, DKIM, DMARC가 모두 패스하는지 확인
2. PTR 레코드가 설정되어 있는지 확인
3. IP가 블랙리스트에 등록되어 있지 않은지 확인
4. 메일 내용이 스팸 필터 규칙을 위반하지 않는지 확인

## AWS Route 53 설정 예시

AWS Route 53을 사용하는 경우:

```bash
# AWS CLI로 레코드 생성
aws route53 change-resource-record-sets \
  --hosted-zone-id Z1234567890ABC \
  --change-batch '{
    "Changes": [{
      "Action": "CREATE",
      "ResourceRecordSet": {
        "Name": "workith.com",
        "Type": "MX",
        "TTL": 300,
        "ResourceRecords": [{"Value": "10 mail.workith.com"}]
      }
    }]
  }'
```

## 보안 권장사항

1. **단계적 적용**: DMARC는 p=none → p=quarantine → p=reject 순으로 단계적으로 적용
2. **모니터링**: DMARC 리포트를 정기적으로 확인하여 정상 메일이 차단되지 않는지 확인
3. **백업 MX**: 주 메일 서버 장애 시를 대비한 백업 MX 서버 구성 고려
4. **Rate Limiting**: 메일 발송 속도 제한 설정
5. **암호화**: TLS 1.2 이상 사용, 약한 암호화 알고리즘 비활성화

## 메일 서버 시작 명령

```bash
# Docker Compose로 메일 서버 시작
cd /home/ec2-user/workith-mail
docker-compose -f docker-compose.aws-mail-server.yml up -d

# 로그 확인
docker-compose -f docker-compose.aws-mail-server.yml logs -f postfix
docker-compose -f docker-compose.aws-mail-server.yml logs -f dovecot
docker-compose -f docker-compose.aws-mail-server.yml logs -f opendkim

# 서비스 상태 확인
docker-compose -f docker-compose.aws-mail-server.yml ps
```

## 참고 자료

- [SPF Record Syntax](http://www.open-spf.org/SPF_Record_Syntax/)
- [DKIM.org](http://www.dkim.org/)
- [DMARC.org](https://dmarc.org/)
- [Postfix Documentation](http://www.postfix.org/documentation.html)
- [Dovecot Documentation](https://doc.dovecot.org/)