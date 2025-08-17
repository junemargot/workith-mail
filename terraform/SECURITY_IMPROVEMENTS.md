# 보안 개선 사항

## 🔐 현재 보안 이슈

### 1. SSH 접근 제한 필요 ⚠️
현재 SSH 보안 그룹이 `0.0.0.0/0`으로 설정되어 있어 누구나 접속 시도가 가능합니다.

**현재 설정:**
```hcl
allowed_ssh_cidrs = ["0.0.0.0/0"]  # 위험!
```

**권장 설정:**
```hcl
allowed_ssh_cidrs = [
  "123.456.789.0/32",   # 개발자 1 사무실 IP
  "123.456.789.1/32",   # 개발자 2 홈 IP
  "123.456.789.2/32",   # VPN 서버 IP
]
```

### 즉시 적용 방법 (AWS Console)
1. EC2 > Security Groups > `sg-054b4e735b3e2566f` (SSH)
2. Inbound rules 편집
3. Source를 `0.0.0.0/0`에서 특정 IP로 변경
4. Save rules

### AWS CLI로 즉시 적용
```bash
# 현재 규칙 삭제
aws ec2 revoke-security-group-ingress \
  --group-id sg-054b4e735b3e2566f \
  --protocol tcp \
  --port 22 \
  --cidr 0.0.0.0/0 \
  --region ap-northeast-2

# 특정 IP만 허용 (예시 - 실제 IP로 변경 필요)
aws ec2 authorize-security-group-ingress \
  --group-id sg-054b4e735b3e2566f \
  --protocol tcp \
  --port 22 \
  --cidr YOUR_IP_ADDRESS/32 \
  --region ap-northeast-2
```

## 🔑 IAM 권한 추가 필요

### SNS 권한 (CloudWatch 알람용)
```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Action": [
        "sns:CreateTopic",
        "sns:Subscribe",
        "sns:SetTopicAttributes",
        "sns:TagResource"
      ],
      "Resource": "arn:aws:sns:ap-northeast-2:935827529759:*"
    }
  ]
}
```

### DLM 권한 (EBS 백업용)
```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Action": [
        "dlm:CreateLifecyclePolicy",
        "dlm:UpdateLifecyclePolicy",
        "dlm:DeleteLifecyclePolicy",
        "dlm:TagResource"
      ],
      "Resource": "*"
    }
  ]
}
```

### DynamoDB 권한 (Terraform 상태 잠금용)
```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Action": [
        "dynamodb:CreateTable",
        "dynamodb:DescribeTable",
        "dynamodb:PutItem",
        "dynamodb:GetItem",
        "dynamodb:DeleteItem"
      ],
      "Resource": "arn:aws:dynamodb:ap-northeast-2:935827529759:table/workith-terraform-lock"
    }
  ]
}
```

## 🛡️ 추가 보안 권장사항

### 1. Secrets Manager 사용
현재 `terraform.tfvars`에 평문으로 저장된 비밀번호들을 AWS Secrets Manager로 이동:

```bash
# 비밀 생성
aws secretsmanager create-secret \
  --name workith-mail/dev/db-password \
  --secret-string "dPrkqlwm_dnjzltm_postgresql_DEV_2025!" \
  --region ap-northeast-2

# Terraform에서 사용
data "aws_secretsmanager_secret_version" "db_password" {
  secret_id = "workith-mail/dev/db-password"
}
```

### 2. VPN 설정
개발팀 전용 VPN 서버 구축하여 SSH 접근을 VPN 경유로만 허용

### 3. Session Manager 사용
SSH 키 없이 AWS Systems Manager Session Manager를 통한 접속:

```bash
# Session Manager 플러그인 설치 후
aws ssm start-session --target i-08379bd94005f2b90 --region ap-northeast-2
```

### 4. CloudTrail 활성화
모든 API 호출 로깅을 위한 CloudTrail 설정:

```bash
aws cloudtrail create-trail \
  --name workith-mail-trail \
  --s3-bucket-name workith-cloudtrail-logs \
  --region ap-northeast-2
```

### 5. GuardDuty 활성화
AWS 환경의 위협 탐지:

```bash
aws guardduty create-detector --enable --region ap-northeast-2
```

## 📋 보안 체크리스트

- [ ] SSH 보안 그룹을 특정 IP로 제한
- [ ] 민감한 정보를 Secrets Manager로 이동
- [ ] CloudTrail 로깅 활성화
- [ ] GuardDuty 위협 탐지 활성화
- [ ] IAM 사용자 MFA 설정
- [ ] S3 버킷 퍼블릭 액세스 차단 확인
- [ ] 사용하지 않는 IAM 권한 제거
- [ ] 정기적인 보안 감사 일정 수립

## 🚨 즉시 조치 필요 사항

1. **SSH 보안 그룹 수정** (위험도: 높음)
   - 현재 전체 인터넷에 열려있음
   - 특정 IP로 제한 필요

2. **비밀번호 관리** (위험도: 중간)
   - terraform.tfvars의 평문 비밀번호
   - Secrets Manager 또는 Parameter Store 사용 권장

3. **로깅 및 모니터링** (위험도: 낮음)
   - CloudTrail 미설정
   - 보안 이벤트 추적 불가

## 📞 보안 이슈 발생 시

1. 즉시 EC2 인스턴스 중지
2. 보안 그룹 규칙 점검
3. CloudWatch Logs 확인
4. 필요시 키페어 교체

```bash
# 긴급 인스턴스 중지
aws ec2 stop-instances --instance-ids i-08379bd94005f2b90 --region ap-northeast-2

# 새 키페어 생성 및 교체
aws ec2 create-key-pair --key-name workith-mail-dev-new --region ap-northeast-2
```