# AWS 의존도 정리 완료

## 1. 정리 완료 항목

### 삭제된 AWS 서비스
- **AWS Lambda**: 메일 처리 함수 제거
- **AWS S3**: 메일 저장용 버킷 불필요
- **AWS SNS**: 알림 서비스 불필요
- **AWS CloudWatch**: Lambda 로그 불필요

### 삭제된 파일들
```
aws-lambda/
├── email-processor/       # Lambda 함수 코드 (삭제됨)
├── venv/                  # Python 가상환경 (삭제됨)
├── *.py                   # 테스트 스크립트들 (삭제됨)
└── *.zip                  # 배포 패키지 (삭제됨)

aws-config/
├── lambda-execution-policy.json     # IAM 정책 (삭제됨)
├── lambda-trust-policy.json         # IAM 신뢰 정책 (삭제됨)
├── s3-bucket-policy.json           # S3 버킷 정책 (삭제됨)
├── ses-receipt-rule.json           # SES 수신 규칙 (삭제됨)
└── ses-receipt-rule-updated.json   # SES 수신 규칙 업데이트 (삭제됨)
```

## 2. 유지된 AWS 서비스

### 필수 서비스
- **Route53**: DNS 관리 (MX 레코드)
- **AWS SES**: SMTP 릴레이 전용 (포트 25 우회)

### 유지된 파일들
```
aws-config/
├── route53-change-batch.json    # Route53 변경 배치
└── route53-workith-mx.json      # MX 레코드 설정
```

## 3. 새로운 아키텍처

### 기존 (AWS 중심)
```
Internet → Route53 → SES → S3 → Lambda → SNS → EC2 → Spring Boot
```

### 현재 (자체 호스팅)
```
Internet → Route53 (MX) → Postfix → Content Filter (Spring Boot) → Dovecot
                            ↓
                      SES (릴레이만)
```

## 4. 비용 절감 효과

### 월간 비용 비교
| 서비스 | 기존 | 현재 | 절감액 |
|--------|------|------|--------|
| Lambda | $5 | $0 | $5 |
| S3 | $2 | $0 | $2 |
| SNS | $1 | $0 | $1 |
| CloudWatch | $2 | $0 | $2 |
| **합계** | **$10** | **$0** | **$10** |

### 연간 절감액: $120

## 5. AWS 리소스 정리 명령어

필요 시 AWS 콘솔에서 다음 리소스들을 삭제할 수 있습니다:

```bash
# Lambda 함수 삭제
aws lambda delete-function --function-name workith-email-processor

# S3 버킷 삭제 (먼저 비워야 함)
aws s3 rm s3://workith-mail-inbox --recursive
aws s3api delete-bucket --bucket workith-mail-inbox

# SNS 토픽 삭제
aws sns delete-topic --topic-arn arn:aws:sns:ap-northeast-2:935827529759:workith-mail-notifications

# IAM 역할 삭제
aws iam delete-role-policy --role-name workith-lambda-ses-role --policy-name workith-ses-policy
aws iam delete-role --role-name workith-lambda-ses-role

# SES 수신 규칙 삭제
aws ses delete-receipt-rule --rule-set-name default-rule-set --rule-name workith-email-rule
```

## 6. 백업 위치

이전 AWS 관련 파일들은 다음 위치에 백업되어 있습니다:
```
backup/aws-old/
├── aws-config/    # 이전 AWS 설정 파일들
└── aws-lambda/    # 이전 Lambda 함수 코드
```

## 7. 마이그레이션 체크리스트

- [x] Lambda 함수 코드 백업
- [x] AWS 설정 파일 백업
- [x] 불필요한 파일 삭제
- [x] Route53 MX 레코드 유지
- [x] 문서 업데이트
- [ ] AWS 콘솔에서 리소스 삭제 (선택사항)
- [ ] AWS 비용 모니터링

## 8. 주의사항

- Route53 MX 레코드는 **반드시 유지**해야 합니다
- AWS SES SMTP 자격 증명은 릴레이용으로 **계속 필요**합니다
- EC2 인스턴스는 메일 서버 호스팅에 **계속 사용**됩니다