# AWS SES 메일 수신 설정 가이드

## 개요
AWS SES는 기본적으로 메일 발송 서비스이지만, 메일 수신도 지원합니다.
하지만 완전한 메일 시스템을 구축하려면 추가 설정이 필요합니다.

## 메일 수신 아키텍처 옵션

### 옵션 1: SES Email Receiving + S3 + Lambda (권장)
```
인터넷 → Route53 (MX) → SES → S3 → Lambda → Application API
```

#### 설정 단계:

1. **Route 53 MX 레코드 설정**
```bash
# MX 레코드 추가
Type: MX
Name: mail.workith.com
Priority: 10
Value: inbound-smtp.ap-northeast-2.amazonaws.com
```

2. **SES Email Receiving Rule 생성**
```bash
# AWS CLI로 규칙 생성
aws ses put-receipt-rule \
  --rule-set-name workith-mail-ruleset \
  --rule '{
    "Name": "workith-mail-receive",
    "Enabled": true,
    "Recipients": ["@workith.com"],
    "Actions": [
      {
        "S3Action": {
          "BucketName": "workith-mail-inbox",
          "ObjectKeyPrefix": "emails/"
        }
      },
      {
        "LambdaAction": {
          "FunctionArn": "arn:aws:lambda:ap-northeast-2:xxx:function:ProcessIncomingMail"
        }
      }
    ]
  }' \
  --region ap-northeast-2
```

3. **Lambda 함수 작성**
```python
import json
import boto3
import email
from email.mime.multipart import MIMEMultipart
from email.mime.text import MIMEText

def lambda_handler(event, context):
    """
    SES에서 수신한 메일을 처리하여 애플리케이션 API로 전달
    """
    ses_event = event['Records'][0]['ses']
    
    # S3에서 메일 내용 가져오기
    s3 = boto3.client('s3')
    bucket = 'workith-mail-inbox'
    key = ses_event['mail']['messageId']
    
    obj = s3.get_object(Bucket=bucket, Key=key)
    raw_email = obj['Body'].read()
    
    # 이메일 파싱
    msg = email.message_from_bytes(raw_email)
    
    # 메일 정보 추출
    mail_data = {
        'messageId': ses_event['mail']['messageId'],
        'from': msg['From'],
        'to': msg['To'],
        'subject': msg['Subject'],
        'date': msg['Date'],
        'body': extract_body(msg),
        'attachments': extract_attachments(msg)
    }
    
    # 애플리케이션 API 호출
    response = requests.post(
        'https://dev.workith.com/api/v1/messages/receive',
        json=mail_data,
        headers={'X-API-Key': 'internal-api-key'}
    )
    
    return {
        'statusCode': 200,
        'body': json.dumps('Email processed successfully')
    }

def extract_body(msg):
    """이메일 본문 추출"""
    body = ""
    if msg.is_multipart():
        for part in msg.walk():
            if part.get_content_type() == "text/plain":
                body = part.get_payload(decode=True).decode()
                break
    else:
        body = msg.get_payload(decode=True).decode()
    return body

def extract_attachments(msg):
    """첨부파일 추출 및 MinIO 업로드"""
    attachments = []
    if msg.is_multipart():
        for part in msg.walk():
            if part.get_content_disposition() == 'attachment':
                filename = part.get_filename()
                content = part.get_payload(decode=True)
                # MinIO에 업로드
                attachment_id = upload_to_minio(filename, content)
                attachments.append({
                    'filename': filename,
                    'attachmentId': attachment_id
                })
    return attachments
```

### 옵션 2: Amazon WorkMail 통합
```
인터넷 → WorkMail → Application API
```

**장점:**
- 완전한 이메일 서비스 (웹메일 UI 포함)
- Active Directory 통합 가능
- 모바일 동기화 지원

**단점:**
- 추가 비용 (사용자당 $4/월)
- 커스터마이징 제한

### 옵션 3: 외부 메일 서비스 + IMAP/POP3 통합
```
Gmail/Outlook → IMAP/POP3 → Application
```

**구현 예시:**
```java
@Service
public class ImapMailReceiver {
    
    @Value("${mail.imap.host}")
    private String host;
    
    @Value("${mail.imap.port}")
    private int port;
    
    @Scheduled(fixedDelay = 60000) // 1분마다 확인
    public void checkNewEmails() {
        Properties props = new Properties();
        props.put("mail.store.protocol", "imaps");
        props.put("mail.imaps.host", host);
        props.put("mail.imaps.port", port);
        props.put("mail.imaps.ssl.enable", "true");
        
        try {
            Session session = Session.getInstance(props);
            Store store = session.getStore("imaps");
            store.connect(username, password);
            
            Folder inbox = store.getFolder("INBOX");
            inbox.open(Folder.READ_WRITE);
            
            // 읽지 않은 메시지 가져오기
            Message[] messages = inbox.search(
                new FlagTerm(new Flags(Flags.Flag.SEEN), false)
            );
            
            for (Message message : messages) {
                processMessage(message);
                // 읽음 처리
                message.setFlag(Flags.Flag.SEEN, true);
            }
            
            inbox.close(false);
            store.close();
            
        } catch (Exception e) {
            log.error("Error checking emails", e);
        }
    }
}
```

## 테스트 시나리오

### 1. 발송 테스트
```bash
# 검증된 이메일로 발송
curl -X POST https://dev.workith.com/api/v1/messages \
  -H "Authorization: Bearer $JWT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "to": ["verified@workith.com"],
    "subject": "SES 발송 테스트",
    "body": "테스트 메일입니다."
  }'
```

### 2. 수신 테스트 (옵션 1 사용 시)
```bash
# 외부에서 메일 발송
echo "Test email" | mail -s "Test Subject" test@mail.workith.com

# CloudWatch 로그 확인
aws logs tail /aws/lambda/ProcessIncomingMail --follow

# S3 버킷 확인
aws s3 ls s3://workith-mail-inbox/emails/
```

### 3. Bounce/Complaint 처리 테스트
```bash
# SNS 토픽 생성
aws sns create-topic --name workith-mail-bounces

# SES Configuration Set에 이벤트 대상 추가
aws ses put-configuration-set-event-destination \
  --configuration-set-name workith-mail-dev \
  --event-destination '{
    "Name": "bounce-complaints",
    "Enabled": true,
    "SNSDestination": {
      "TopicARN": "arn:aws:sns:ap-northeast-2:xxx:workith-mail-bounces"
    },
    "MatchingEventTypes": ["bounce", "complaint", "delivery", "reject"]
  }'
```

## 모니터링 및 알림

### CloudWatch 대시보드 생성
```json
{
  "widgets": [
    {
      "type": "metric",
      "properties": {
        "metrics": [
          ["AWS/SES", "Send"],
          [".", "Bounce"],
          [".", "Complaint"],
          [".", "Delivery"]
        ],
        "period": 300,
        "stat": "Sum",
        "region": "ap-northeast-2",
        "title": "SES 메일 통계"
      }
    },
    {
      "type": "metric",
      "properties": {
        "metrics": [
          ["AWS/SES", "Reputation.DeliveryReputationRating"],
          [".", "Reputation.BounceRate"],
          [".", "Reputation.ComplaintRate"]
        ],
        "period": 3600,
        "stat": "Average",
        "region": "ap-northeast-2",
        "title": "SES 평판 지표"
      }
    }
  ]
}
```

### 알림 설정
```bash
# CloudWatch 알람 생성 (Bounce Rate > 5%)
aws cloudwatch put-metric-alarm \
  --alarm-name high-bounce-rate \
  --alarm-description "Alert when bounce rate exceeds 5%" \
  --metric-name Reputation.BounceRate \
  --namespace AWS/SES \
  --statistic Average \
  --period 3600 \
  --threshold 0.05 \
  --comparison-operator GreaterThanThreshold \
  --evaluation-periods 1
```

## Production 전환 체크리스트

1. **SES Sandbox 모드 해제 요청**
   - AWS Support에 프로덕션 액세스 요청
   - 사용 사례 및 예상 발송량 설명
   - 스팸 방지 정책 제출

2. **도메인 인증 설정**
   - DKIM 서명 활성화
   - SPF 레코드 설정
   - DMARC 정책 구성

3. **발송 평판 관리**
   - Bounce/Complaint 비율 모니터링
   - Suppression List 관리
   - 점진적 발송량 증가

4. **보안 강화**
   - IAM 권한 최소화
   - API 키 로테이션
   - VPC 엔드포인트 사용

5. **백업 및 복구**
   - 메일 데이터 백업 정책
   - 재해 복구 계획
   - 데이터 보존 정책

## 비용 최적화

### 예상 비용 (월 10,000명 사용자 기준)
- **SES 발송**: $0.10/1000개 메일 = ~$10/월
- **SES 수신**: $0.09/1000개 메일 = ~$9/월
- **S3 저장**: $0.023/GB = ~$5/월
- **Lambda 실행**: $0.20/백만 요청 = ~$2/월
- **총 예상 비용**: ~$26/월

### 비용 절감 팁
1. Configuration Set으로 불필요한 발송 차단
2. S3 Lifecycle Policy로 오래된 메일 삭제
3. Reserved Capacity 할인 활용
4. CloudWatch 로그 보존 기간 최적화