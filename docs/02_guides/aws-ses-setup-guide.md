# AWS SES 설정 가이드

## 개요

Workith Mail 프로젝트는 AWS EC2 환경에서 포트 25번이 차단되어 있는 제약을 우회하기 위해 AWS SES(Simple Email Service)를 사용하여 메일 발송 기능을 구현합니다.

## 아키텍처

```
┌─────────────┐     ┌─────────────┐     ┌─────────────┐
│   Backend   │────▶│   AWS SES   │────▶│  수신자     │
│  Application│     │   Service   │     │  메일서버   │
└─────────────┘     └─────────────┘     └─────────────┘
       │                    │
       │                    │
       ▼                    ▼
┌─────────────┐     ┌─────────────┐
│   로컬 개발  │     │  CloudWatch │
│   (MailHog) │     │  Monitoring │
└─────────────┘     └─────────────┘
```

## 환경별 설정

### 1. 로컬 개발 환경 (Local)
- **Provider**: SMTP (MailHog)
- **포트**: 1025
- **인증**: 불필요
- **용도**: 개발 중 메일 테스트

### 2. AWS 개발 환경 (Dev)
- **Provider**: AWS SES
- **모드**: Sandbox
- **제한**: 
  - 일일 200통
  - 초당 14통
  - 검증된 이메일 주소로만 발송 가능

### 3. AWS 운영 환경 (Prod)
- **Provider**: AWS SES
- **모드**: Production
- **제한**:
  - 일일 50,000통
  - 초당 50통
  - 모든 이메일 주소로 발송 가능

## AWS SES 초기 설정

### 1. SES 서비스 활성화

```bash
# AWS CLI를 통한 SES 활성화 확인
aws ses get-send-quota --region ap-northeast-2
```

### 2. 이메일 주소 검증 (Sandbox 모드)

개발 환경에서는 Sandbox 모드이므로 발신/수신 이메일 주소를 모두 검증해야 합니다.

```bash
# 발신 이메일 검증
aws ses verify-email-identity \
  --email-address dev@workith.com \
  --region ap-northeast-2

# 테스트용 수신 이메일 검증
aws ses verify-email-identity \
  --email-address test@example.com \
  --region ap-northeast-2
```

### 3. 도메인 검증 (Production)

운영 환경에서는 도메인 전체를 검증합니다.

```bash
# 도메인 검증 시작
aws ses verify-domain-identity \
  --domain workith.com \
  --region ap-northeast-2
```

Route 53 또는 도메인 DNS에 다음 레코드 추가:
- TXT 레코드: `_amazonses.workith.com`
- DKIM 레코드: SES 콘솔에서 제공하는 CNAME 레코드 3개

### 4. Configuration Set 생성

메일 발송 통계 및 이벤트 추적을 위한 Configuration Set을 생성합니다.

```bash
# 개발 환경용
aws ses put-configuration-set \
  --configuration-set Name=workith-mail-dev \
  --region ap-northeast-2

# 운영 환경용
aws ses put-configuration-set \
  --configuration-set Name=workith-mail-prod \
  --region ap-northeast-2
```

### 5. 이벤트 알림 설정

반송(Bounce) 및 불만(Complaint) 처리를 위한 SNS 토픽 설정:

```bash
# SNS 토픽 생성
aws sns create-topic --name ses-bounce-notifications
aws sns create-topic --name ses-complaint-notifications

# 이메일 구독 추가
aws sns subscribe \
  --topic-arn arn:aws:sns:ap-northeast-2:ACCOUNT_ID:ses-bounce-notifications \
  --protocol email \
  --notification-endpoint admin@workith.com
```

## IAM 권한 설정

EC2 인스턴스 또는 ECS 태스크에 필요한 IAM 정책:

```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Action": [
        "ses:SendEmail",
        "ses:SendRawEmail",
        "ses:SendTemplatedEmail",
        "ses:SendBulkTemplatedEmail",
        "ses:GetSendQuota",
        "ses:GetSendStatistics",
        "ses:VerifyEmailIdentity",
        "ses:GetIdentityVerificationAttributes"
      ],
      "Resource": "*"
    },
    {
      "Effect": "Allow",
      "Action": [
        "ses:PutConfigurationSetEventDestination",
        "ses:GetConfigurationSet"
      ],
      "Resource": [
        "arn:aws:ses:ap-northeast-2:*:configuration-set/workith-mail-*"
      ]
    }
  ]
}
```

## 애플리케이션 설정

### application-aws-dev.yml
```yaml
spring:
  mail:
    provider: ses

aws:
  ses:
    region: ap-northeast-2
    from-email: dev@workith.com
    from-name: "Workith Mail Dev"
    sandbox-mode: true
    configuration-set: workith-mail-dev
    max-send-rate: 14
    max-send-quota: 200
```

### application-aws-prod.yml
```yaml
spring:
  mail:
    provider: ses

aws:
  ses:
    region: ap-northeast-2
    from-email: noreply@workith.com
    from-name: "Workith Mail"
    sandbox-mode: false
    configuration-set: workith-mail-prod
    max-send-rate: 50
    max-send-quota: 50000
    verify-domain: workith.com
    dkim-enabled: true
```

## Sandbox 모드 해제 (Production 전환)

운영 환경에서 모든 이메일 주소로 발송하려면 Sandbox 모드를 해제해야 합니다.

1. AWS Support Center에서 케이스 생성
2. Service limit increase 요청
3. 다음 정보 제공:
   - 예상 일일 발송량
   - 이메일 유형 (트랜잭션, 마케팅 등)
   - 반송/불만 처리 프로세스
   - 옵트아웃 메커니즘

## 모니터링 및 알림

### CloudWatch 메트릭
- `Send`: 발송 시도 수
- `Bounce`: 반송률
- `Complaint`: 불만 제기율
- `Reputation.DeliveryDelay`: 배달 지연
- `Reputation.BounceRate`: 평판 반송률

### 알람 설정
```bash
# 반송률 알람 (5% 초과시)
aws cloudwatch put-metric-alarm \
  --alarm-name ses-high-bounce-rate \
  --alarm-description "Alert when SES bounce rate exceeds 5%" \
  --metric-name Reputation.BounceRate \
  --namespace AWS/SES \
  --statistic Average \
  --period 900 \
  --threshold 0.05 \
  --comparison-operator GreaterThanThreshold
```

## 테스트 방법

### 1. 로컬 환경 테스트
```bash
# MailHog 실행
docker run -d -p 1025:1025 -p 8025:8025 mailhog/mailhog

# 웹 UI 접속: http://localhost:8025
```

### 2. SES Simulator 주소 사용
AWS SES는 테스트용 특수 이메일 주소를 제공합니다:
- `success@simulator.amazonses.com`: 성공
- `bounce@simulator.amazonses.com`: 반송
- `complaint@simulator.amazonses.com`: 불만
- `suppressionlist@simulator.amazonses.com`: 억제 목록

### 3. 발송 테스트 코드
```java
@Test
void testSendEmail() {
    EmailRequest request = EmailRequest.builder()
        .to(List.of("success@simulator.amazonses.com"))
        .subject("테스트 메일")
        .body("AWS SES 테스트입니다.")
        .build();
    
    EmailResponse response = emailService.sendEmail(request);
    assertNotNull(response.getMessageId());
}
```

## 문제 해결

### 1. "Email address not verified" 오류
- Sandbox 모드에서는 수신자 이메일도 검증 필요
- `aws ses verify-email-identity` 명령으로 검증

### 2. "Sending rate exceeded" 오류
- 초당 발송 제한 초과
- 재시도 로직 구현 또는 발송 속도 조절

### 3. "Daily sending quota exceeded" 오류
- 일일 발송 한도 초과
- AWS Support에 한도 증가 요청

### 4. 높은 반송률 문제
- 이메일 목록 정리
- 더블 옵트인 구현
- 반송 이메일 자동 제거 로직 추가

## 비용 최적화

### 예상 비용 (서울 리전)
- 발송: $0.10 / 1,000 이메일
- 수신: $0.10 / 1,000 이메일
- 첨부파일: 추가 데이터 전송 비용

### 비용 절감 방법
1. Configuration Set으로 불필요한 발송 방지
2. 반송/불만 이메일 자동 필터링
3. 배치 발송으로 API 호출 최소화
4. 템플릿 사용으로 데이터 전송량 감소

## 보안 고려사항

1. **IAM 권한 최소화**
   - 필요한 액션만 허용
   - 리소스 기반 정책 사용

2. **발신 도메인 보호**
   - SPF 레코드 설정
   - DKIM 서명 활성화
   - DMARC 정책 구현

3. **민감 정보 보호**
   - 이메일 내용 암호화 고려
   - PII 데이터 마스킹

4. **악용 방지**
   - Rate limiting 구현
   - 수신자 검증 로직
   - 스팸 필터링

## 참고 자료

- [AWS SES 개발자 가이드](https://docs.aws.amazon.com/ses/latest/dg/Welcome.html)
- [SES API 레퍼런스](https://docs.aws.amazon.com/ses/latest/APIReference/Welcome.html)
- [SES 모범 사례](https://docs.aws.amazon.com/ses/latest/dg/best-practices.html)
- [이메일 전송 평판 관리](https://docs.aws.amazon.com/ses/latest/dg/reputation-dashboard.html)