# AWS SES Email Integration

## 개요
Workith Mail 시스템에 AWS SES(Simple Email Service)를 통합하여 안정적인 이메일 발송 기능을 구현했습니다.

## 문제 상황
- **초기 문제**: 테스트 메일(AWS CLI)은 정상 발송되나, API와 웹 인터페이스를 통한 메일이 발송되지 않음
- **근본 원인**: `EmailService`가 `mail.provider=ses` 설정에도 불구하고 실제로는 JavaMailSender(SMTP)만 사용하고 있었음
- **영향**: 웹 애플리케이션에서 작성한 메일이 실제로 발송되지 않아 사용자가 메일을 받을 수 없었음

## 해결 방법

### 1. SesEmailService 구현
AWS SDK v2를 사용하여 완전한 SES 이메일 서비스를 구현했습니다.

**주요 기능:**
- AWS SES 클라이언트 초기화 및 관리
- 모든 이메일 필드 지원 (to, cc, bcc, HTML/text body)
- 비동기 메일 발송 (`@Async`)
- 상세한 에러 처리 및 로깅
- SES 특화 예외 처리 (MessageRejectedException, MailFromDomainNotVerifiedException 등)

### 2. EmailService 수정
Provider 설정에 따라 적절한 서비스로 라우팅하도록 수정했습니다.

```java
if ("ses".equals(emailProperties.getProvider())) {
    if (sesEmailService != null) {
        return sesEmailService.sendMail(message);
    }
} else {
    // SMTP 모드 사용
}
```

### 3. 설정 파일 구성
다양한 환경에 대응할 수 있도록 프로파일별 설정을 구성했습니다.

- `application.yml`: 기본 설정 (AWS SES 사용)
- `application-ses-local.yml`: 로컬 DB + AWS SES 테스트용
- `application-aws-dev.yml`: AWS 개발 환경용

## 구현 상세

### SesEmailService 클래스 구조
```java
@Service
@ConditionalOnProperty(name = "mail.provider", havingValue = "ses")
public class SesEmailService {
    private final SesClient sesClient;
    
    // AWS SES 클라이언트 초기화
    // 메일 발송 메서드
    // 서비스 가용성 확인
    // 테스트 메일 발송
}
```

### 설정 구조
```yaml
mail:
  provider: ses
  default-from-email: joonsung.um@gmail.com
  default-from-name: "Workith Mail System"
  
  ses:
    region: ap-northeast-2
    from-email: joonsung.um@gmail.com
    from-name: "Workith Mail"
    max-retries: 3
```

## AWS SES 설정 요구사항

### 1. AWS 자격 증명
- AWS CLI 설정 또는 환경 변수 필요
- `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`
- 또는 IAM 역할 (EC2 인스턴스)

### 2. 이메일 검증 (Sandbox 모드)
SES Sandbox 모드에서는 발신자와 수신자 모두 검증이 필요합니다.

```bash
# 이메일 검증 스크립트
./scripts/verify-emails.sh your-email@gmail.com
```

### 3. 리전 설정
- 기본 리전: `ap-northeast-2` (서울)
- 설정 파일에서 변경 가능

## 테스트 도구

### 1. verify-emails.sh
이메일 주소를 AWS SES에 검증하는 스크립트
```bash
./scripts/verify-emails.sh joonsung.um@gmail.com
```

### 2. test-ses-mail.sh
다양한 형태의 테스트 메일을 발송하는 스크립트
- 단순 텍스트 메일
- HTML 메일
- 첨부파일 포함 메일

### 3. test-api-mail-send.sh
API를 통한 메일 발송 테스트
```bash
./scripts/test-api-mail-send.sh
```

### 4. check-ses-logs.sh
SES 발송 통계 및 상태 확인
```bash
./scripts/check-ses-logs.sh
```

## 모니터링 및 디버깅

### 로그 확인
```bash
# 백엔드 로그에서 SES 관련 내용 확인
grep -E "SES|EmailService" backend.log

# 실시간 로그 모니터링
tail -f backend.log | grep "AWS SES"
```

### AWS SES 콘솔
- 발송 통계: AWS Console > SES > Sending Statistics
- 이메일 검증 상태: AWS Console > SES > Verified Identities
- Configuration Sets: 이벤트 추적 및 모니터링

### 주요 로그 메시지
- `AWS SES EmailService 초기화 완료`: SES 서비스 정상 초기화
- `AWS SES 메일 발송 성공`: 메일 발송 성공
- `AWS SES 메일 거부됨`: 검증되지 않은 이메일 또는 정책 위반

## 트러블슈팅

### 1. 메일이 도착하지 않는 경우
- Gmail 스팸함 확인
- AWS SES 검증 이메일 목록 확인
- 백엔드 로그에서 에러 메시지 확인

### 2. 자격 증명 오류
```bash
# AWS 자격 증명 확인
aws sts get-caller-identity

# AWS CLI 설정
aws configure
```

### 3. Sandbox 제한
- Sandbox 모드에서는 검증된 이메일로만 발송 가능
- 일일 200통, 초당 1통 제한
- Production 전환 필요시 AWS Support 요청

## 향후 개선사항

### 단기 과제
1. Configuration Set 설정으로 이벤트 추적
2. Bounce/Complaint 처리 로직 구현
3. 템플릿 기반 이메일 발송

### 장기 과제
1. SES Production 모드 전환
2. 이메일 수신 기능 구현 (SES + S3 + Lambda)
3. 이메일 분석 및 통계 대시보드
4. 대량 메일 발송 최적화

## 참고 자료
- [AWS SES Documentation](https://docs.aws.amazon.com/ses/)
- [Spring Boot Mail Configuration](https://docs.spring.io/spring-boot/docs/current/reference/html/application-properties.html#application-properties.mail)
- [AWS SDK for Java v2](https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/)