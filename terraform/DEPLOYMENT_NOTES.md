# 📝 Terraform 배포 노트

## 배포 정보
- **배포일**: 2025-08-17
- **배포자**: Workith Mail Team
- **환경**: Development (dev)
- **리전**: ap-northeast-2 (서울)

## 🚀 배포된 리소스 요약

### 핵심 인프라
| 리소스 | ID/값 | 상태 |
|--------|-------|------|
| EC2 인스턴스 | i-08379bd94005f2b90 | ✅ 실행 중 |
| 퍼블릭 IP | 43.200.102.221 | ✅ 활성 |
| 도메인 | dev.workith.com | ✅ 연결됨 |
| VPC | vpc-0cf549b5ba00bb1cf | ✅ 생성됨 |
| SSH 보안그룹 | sg-054b4e735b3e2566f | ✅ 적용됨 |
| 웹 보안그룹 | sg-0ad7b04e9a1ea3e90 | ✅ 적용됨 |

### Lambda 스케줄러
- **함수명**: workith-mail-dev-start-instance
- **운영 시간**: 평일 09:00 - 19:00 (KST)
- **상태**: ⚠️ EventBridge 규칙 오류로 비활성화

## ⚠️ 미해결 이슈

### 1. EventBridge Cron 표현식 오류
```hcl
# 현재 (오류)
schedule_expression = "cron(0 0 ? * MON-FRI *)"

# 수정 필요
schedule_expression = "cron(0 0 ? * 2-6 *)"  # 월-금
```
**영향**: Lambda 자동 시작/중지 기능 작동 안 함
**임시 조치**: 수동으로 EC2 인스턴스 시작/중지 필요

### 2. 권한 부족으로 비활성화된 기능
- **SNS 토픽**: CloudWatch 알람 사용 불가
- **DLM 백업 정책**: EBS 자동 스냅샷 사용 불가
- **DynamoDB 상태 잠금**: Terraform 동시 작업 방지 기능 없음

### 3. Cloud-init 스크립트 이슈 (해결됨)
- Amazon Linux 2023의 curl-minimal 패키지 충돌
- user-data.sh 스크립트 수정으로 해결

## 📌 중요 접속 정보

### SSH 접속
```bash
# IP로 접속
ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@43.200.102.221

# 도메인으로 접속
ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@dev.workith.com
```

### 서비스 URL
- **애플리케이션**: https://dev.workith.com
- **MailHog**: http://43.200.102.221:8025
- **MinIO Console**: http://43.200.102.221:9001
- **Swagger UI**: https://dev.workith.com/swagger-ui.html

### AWS 콘솔 직접 링크
- [EC2 인스턴스](https://ap-northeast-2.console.aws.amazon.com/ec2/v2/home?region=ap-northeast-2#InstanceDetails:instanceId=i-08379bd94005f2b90)
- [VPC 대시보드](https://ap-northeast-2.console.aws.amazon.com/vpc/home?region=ap-northeast-2#VpcDetails:VpcId=vpc-0cf549b5ba00bb1cf)
- [Route53 호스팅 영역](https://console.aws.amazon.com/route53/v2/hostedzones)

## 💰 비용 최적화

### 현재 설정
- **인스턴스 타입**: t4g.small (ARM 기반, 비용 효율적)
- **운영 시간**: 평일 09:00-19:00 (주 50시간)
- **예상 비용**: 월 $12-15

### 비용 절감 방안
1. Lambda 스케줄러 수정하여 자동 시작/중지 활성화
2. 불필요한 시간대 인스턴스 중지
3. 개발 완료 후 인스턴스 타입 재검토

## 🔐 보안 개선 필요사항

### 즉시 개선 필요
1. **SSH 접근 제한**: 현재 0.0.0.0/0 → 특정 IP로 제한
   ```bash
   # Security Group 수정 필요
   aws ec2 modify-security-group-rules \
     --group-id sg-054b4e735b3e2566f \
     --security-group-rules "..." 
   ```

2. **HTTPS 인증서**: Let's Encrypt 자동 갱신 설정 확인

### 추후 개선사항
- IAM 역할 최소 권한 원칙 적용
- AWS Systems Manager Session Manager 활용
- CloudWatch 로그 암호화

## 📋 다음 단계

### 즉시 수정 필요
1. [ ] EventBridge cron 표현식 수정
2. [ ] SSH 보안 그룹 IP 제한
3. [ ] Lambda 스케줄러 테스트

### 권한 획득 후 활성화
1. [ ] SNS 토픽 생성 및 CloudWatch 알람 설정
2. [ ] DLM 백업 정책 활성화
3. [ ] DynamoDB 상태 잠금 테이블 생성

### 모니터링 설정
1. [ ] CloudWatch 대시보드 구성
2. [ ] 비용 알림 설정
3. [ ] 인스턴스 상태 체크 자동화

## 🔧 유용한 명령어

### Terraform
```bash
# 현재 상태 확인
terraform show

# 특정 리소스 상태
terraform state show module.ec2.aws_instance.main

# 출력값 확인
terraform output -json
```

### AWS CLI
```bash
# EC2 인스턴스 상태
aws ec2 describe-instances --instance-ids i-08379bd94005f2b90 --region ap-northeast-2

# 인스턴스 시작
aws ec2 start-instances --instance-ids i-08379bd94005f2b90 --region ap-northeast-2

# 인스턴스 중지
aws ec2 stop-instances --instance-ids i-08379bd94005f2b90 --region ap-northeast-2

# CloudWatch 로그 확인
aws logs tail /aws/lambda/workith-mail-dev-scheduler --follow --region ap-northeast-2
```

## 📞 문의
- DevOps Team: admin@workith.com
- 긴급 연락처: [담당자 연락처]

---
*이 문서는 2025-08-17 배포 시점 기준으로 작성되었습니다.*