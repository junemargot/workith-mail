# Terraform Infrastructure for Workith Mail

## 📋 개요

Workith Mail 프로젝트의 AWS 인프라를 관리하는 Terraform 구성입니다.

## 🚦 현재 상태

- **백엔드**: ✅ S3 버킷 구성 완료
- **계획**: ✅ 48개 리소스 생성 준비 완료
- **배포**: ✅ 완료 (2025-08-17 배포 성공)
- **EC2 인스턴스**: 🟢 실행 중 (i-08379bd94005f2b90)

## 🔐 Git에서 제외되는 파일들

다음 파일들은 민감한 정보를 포함하므로 `.gitignore`에 추가되어 있습니다:

| 파일 패턴 | 설명 | 포함 정보 |
|-----------|------|-----------|
| `terraform.tfvars` | Terraform 변수 파일 | OAuth 시크릿, JWT 토큰, DB 패스워드 등 |
| `*.auto.tfvars` | 자동 로드 변수 파일 | 환경별 민감한 설정 |
| `tfplan`, `*.tfplan` | Terraform 실행 계획 | 변수 값이 포함된 바이너리 파일 |
| `*.tfstate` | Terraform 상태 파일 | 인프라 리소스 ID, ARN 등 |
| `.terraform/` | Terraform 작업 디렉토리 | 프로바이더 바이너리, 모듈 캐시 |

## 📦 배포된 리소스 정보

### EC2 인스턴스
- **인스턴스 ID**: `i-08379bd94005f2b90`
- **퍼블릭 IP**: `43.200.102.221`
- **프라이빗 IP**: `10.0.1.187`
- **퍼블릭 DNS**: `ec2-43-200-102-221.ap-northeast-2.compute.amazonaws.com`
- **도메인**: `dev.workith.com`
- **인스턴스 타입**: `t4g.small` (ARM 기반)
- **SSH 접속**: `ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@43.200.102.221`

### 네트워크 구성
- **VPC ID**: `vpc-0cf549b5ba00bb1cf`
- **VPC CIDR**: `10.0.0.0/16`
- **퍼블릭 서브넷**: 
  - `subnet-0d7aca25cc77a6ae8`
  - `subnet-0f6678f854c60d5ed`
- **프라이빗 서브넷**:
  - `subnet-097b3ed3b9d35cf3e`
  - `subnet-05a6c0bb81db53f3f`

### 보안 그룹
- **SSH 보안 그룹**: `sg-054b4e735b3e2566f`
- **웹 보안 그룹**: `sg-0ad7b04e9a1ea3e90`
- **허용된 SSH CIDR**: `0.0.0.0/0` (⚠️ 보안을 위해 특정 IP로 제한 권장)

### 모니터링 URL
- **애플리케이션**: https://dev.workith.com
- **MailHog**: http://43.200.102.221:8025
- **MinIO Console**: http://43.200.102.221:9001
- **Grafana**: http://43.200.102.221:3001
- **Prometheus**: http://43.200.102.221:9090
- **Health Check**: https://dev.workith.com/actuator/health
- **Swagger UI**: https://dev.workith.com/swagger-ui.html

### Lambda 스케줄러
- **함수명**: `workith-mail-dev-start-instance`
- **시작 시간**: 평일 09:00 (KST)
- **종료 시간**: 평일 19:00 (KST)
- **로그 그룹**: `/aws/lambda/workith-mail-dev-scheduler`

### AWS SES 구성
- **Configuration Set**: `workith-mail-dev`
- **모드**: Sandbox (개발 환경)
- **일일 발송 한도**: 200
- **초당 발송 한도**: 14
- **발신 이메일**: `dev@workith.com`

## 🏗️ 인프라 구성

### 주요 모듈
- **VPC**: 네트워크 구성 (Public/Private 서브넷)
- **EC2**: 애플리케이션 서버 인스턴스
- **Security Groups**: 보안 그룹 설정
- **SES**: 이메일 발송 서비스
- **Lambda**: EC2 인스턴스 스케줄러 (비용 최적화)
- **Route53**: DNS 관리

### 백엔드 구성
- **S3 버킷**: Terraform 상태 파일 저장
  - 버킷명: `workith-terraform-state`
  - 리전: `ap-northeast-2` (서울)
  - 암호화: 활성화
- **DynamoDB**: 상태 잠금 (현재 비활성화 - 권한 이슈)

## 🚀 초기 설정

### 1. AWS 자격 증명 구성
```bash
# AWS CLI 프로필 설정
aws configure --profile workith-manager

# 또는 환경 변수 설정
export AWS_PROFILE=workith-manager
```

### 2. EC2 키페어 생성 및 관리

#### 키페어 생성
AWS CLI로 EC2 키페어를 생성합니다:
```bash
# 키페어 생성 및 로컬 저장
aws ec2 create-key-pair \
  --key-name workith-mail-dev \
  --region ap-northeast-2 \
  --query 'KeyMaterial' \
  --output text > ~/workith-mail-dev.pem

# 권한 설정
chmod 400 ~/workith-mail-dev.pem
```

#### Parameter Store에 안전하게 저장
```bash
# AWS Systems Manager Parameter Store에 업로드
aws ssm put-parameter \
  --name "/workith/dev/ssh-key" \
  --type "SecureString" \
  --value "$(cat ~/workith-mail-dev.pem)" \
  --description "Workith Mail Dev EC2 SSH Key Pair" \
  --region ap-northeast-2
```

#### 팀원이 키페어 다운로드
```bash
# Parameter Store에서 키 다운로드
aws ssm get-parameter \
  --name "/workith/dev/ssh-key" \
  --with-decryption \
  --region ap-northeast-2 \
  --query 'Parameter.Value' \
  --output text > ~/.ssh/workith-mail-dev.pem

# 권한 설정
chmod 400 ~/.ssh/workith-mail-dev.pem
```

**현재 설정**:
- 키페어 이름: `workith-mail-dev`
- 리전: `ap-northeast-2` (서울)
- Parameter Store 경로: `/workith/dev/ssh-key`

### 3. Terraform 변수 설정
```bash
# terraform.tfvars 파일 생성 (terraform.tfvars.example 참고)
cp terraform.tfvars.example terraform.tfvars

# terraform.tfvars 파일 편집하여 실제 값 입력
vim terraform.tfvars

# 필수 변수 설정
# - google_client_id: Google OAuth2 클라이언트 ID
# - google_client_secret: Google OAuth2 클라이언트 시크릿  
# - jwt_secret: JWT 토큰 시크릿 키
# - key_pair_name: EC2 접속용 SSH 키페어 이름 (workith-mail)
# - domain_name: Route53에 등록된 도메인명 (workith.com)
# - 각종 패스워드: DB, Redis, MinIO 등
```

⚠️ **보안 주의**: 
- `terraform.tfvars` 파일은 민감한 정보를 포함하므로 절대 Git에 커밋하지 마세요
- `tfplan` 파일도 변수 값이 포함되므로 Git에 커밋하지 마세요
- 두 파일 모두 `.gitignore`에 이미 추가되어 있습니다

### 4. Terraform 초기화 및 배포
```bash
# Terraform 초기화 (S3 백엔드 설정 포함)
terraform init

# 실행 계획 확인
terraform plan

# 계획을 파일로 저장
terraform plan -out=tfplan

# 저장된 계획으로 인프라 배포
terraform apply tfplan

# 또는 직접 배포
terraform apply
```

## 📝 백엔드 설정 이슈 및 해결

### 문제 상황
- Terraform 상태 관리를 위한 S3 백엔드 설정 시 버킷이 존재하지 않는 오류 발생
- DynamoDB 테이블 생성 권한 부족

### 해결 과정

#### 1. S3 버킷 생성
별도의 Terraform 구성으로 S3 버킷을 먼저 생성:

```hcl
# backend-setup.tf (임시 파일)
resource "aws_s3_bucket" "terraform_state" {
  bucket = "workith-terraform-state"
  
  tags = {
    Name        = "Terraform State Bucket"
    Environment = "shared"
    Project     = "workith-mail"
  }
}

# 버전 관리, 암호화, 퍼블릭 액세스 차단 설정 포함
```

#### 2. 백엔드 마이그레이션
```bash
# 1. 로컬 백엔드로 S3 버킷 생성
terraform init
terraform apply

# 2. main.tf의 backend 블록 수정
backend "s3" {
  bucket  = "workith-terraform-state"
  key     = "dev/terraform.tfstate"
  region  = "ap-northeast-2"
  encrypt = true
  # dynamodb_table = "workith-terraform-lock"  # 권한 부족으로 비활성화
}

# 3. S3 백엔드로 마이그레이션
terraform init -reconfigure
```

### 현재 상태
- ✅ S3 버킷 생성 및 상태 저장 완료 (`workith-terraform-state`)
- ✅ 버전 관리 및 암호화 활성화
- ✅ Terraform 구성 오류 수정 완료
  - EC2 모듈 aws_region 변수 추가
  - SES 모듈 reputation_tracking_enabled 속성 제거
  - SESv2 API로 event destination 리소스 타입 변경
- ✅ S3 버킷 삭제 방지 (terraform state rm 실행)
- ⚠️ DynamoDB 테이블 미생성 (상태 잠금 비활성화)
  - 단일 개발자 환경에서는 문제없음
  - 추후 권한 획득 시 활성화 권장

## 🔐 SSH 접속 방법

### EC2 인스턴스 접속 (배포 후)

#### 1. 키페어 준비
로컬에 키페어가 없는 경우 Parameter Store에서 다운로드:
```bash
# Parameter Store에서 키 다운로드
aws ssm get-parameter \
  --name "/workith/dev/ssh-key" \
  --with-decryption \
  --region ap-northeast-2 \
  --query 'Parameter.Value' \
  --output text > ~/.ssh/workith-mail-dev.pem

# 권한 설정
chmod 400 ~/.ssh/workith-mail-dev.pem
```

#### 2. SSH 접속
```bash
# IP 주소로 접속
ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@43.200.102.221

# 도메인으로 접속 (DNS 설정 완료)
ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@dev.workith.com
```

#### 3. SSH 설정 파일 (선택사항)
`~/.ssh/config`에 추가하여 간편하게 접속:
```
Host workith-dev
  HostName dev.workith.com
  User ec2-user
  IdentityFile ~/.ssh/workith-mail-dev.pem
  StrictHostKeyChecking no
```

이후 간단히 접속:
```bash
ssh workith-dev
```

### 필요한 IAM 권한
팀원이 키페어를 다운로드하려면 다음 IAM 권한이 필요합니다:
```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Action": [
        "ssm:GetParameter"
      ],
      "Resource": "arn:aws:ssm:ap-northeast-2:*:parameter/workith/dev/ssh-key"
    }
  ]
}
```

## 🔧 일반 사용법

### 인프라 변경
```bash
# 변경사항 확인
terraform plan

# 변경사항 적용
terraform apply

# 특정 모듈만 적용
terraform apply -target=module.ec2
```

### 인프라 삭제
```bash
# 리소스 삭제 계획 확인
terraform plan -destroy

# 전체 인프라 삭제 (주의!)
terraform destroy
```

### 상태 관리
```bash
# 현재 상태 확인
terraform show

# 특정 리소스 상태 확인
terraform state show module.ec2.aws_instance.main

# 상태 목록 확인
terraform state list
```

## 📁 프로젝트 구조

```
terraform/
├── main.tf              # 메인 Terraform 구성
├── variables.tf         # 변수 정의
├── outputs.tf          # 출력 값 정의
├── terraform.tfvars.example  # 변수 예제 파일
├── modules/            # Terraform 모듈
│   ├── vpc/           # VPC 네트워크 구성
│   ├── ec2/           # EC2 인스턴스 구성
│   ├── security/      # 보안 그룹 구성
│   ├── ses/           # SES 이메일 서비스
│   └── lambda/        # Lambda 함수 구성
└── scripts/           # 사용자 데이터 스크립트
    └── user-data.sh   # EC2 초기화 스크립트
```

## ⚠️ 주의사항

1. **사전 준비사항**
   - ✅ EC2 키페어 `workith-mail-dev` 생성 완료 (Parameter Store에 저장됨)
   - Route53에 도메인 `workith.com` 등록 필요
   - Google OAuth2 클라이언트 생성 필요

2. **상태 파일 관리**
   - S3 버킷의 상태 파일을 직접 수정하지 마세요
   - 항상 `terraform` 명령어를 통해 변경하세요
   - 백엔드 S3 버킷: `workith-terraform-state`

3. **권한 요구사항**
   - EC2, VPC, Security Group 생성/수정 권한
   - S3 버킷 읽기/쓰기 권한
   - Route53 레코드 수정 권한
   - SES 설정 권한
   - Lambda 함수 생성 권한
   - IAM 역할 및 정책 생성 권한
   - CloudWatch 로그 및 알람 생성 권한

4. **비용 최적화**
   - Lambda 스케줄러로 평일 09:00-19:00 (KST)만 EC2 운영
   - 개발 환경은 t4g.small 인스턴스 사용 (ARM 기반)
   - CloudWatch 로그 7일 보존
   - EBS 스냅샷 7일 보존

5. **보안**
   - 민감한 정보는 terraform.tfvars에 저장 (Git 제외)
   - tfplan 파일도 Git에서 제외 (변수 값 포함)
   - SSH 접근은 화이트리스트 IP만 허용 (현재 0.0.0.0/0 - 변경 필요)
   - 모든 EBS 볼륨 암호화
   - EC2 메타데이터 서비스 v2 (IMDSv2) 사용

## ⚠️ 배포 중 발생한 이슈 및 해결 상태

### 1. EventBridge Cron 표현식 문제
- **문제**: `cron(0 0 ? * MON-FRI *)` 표현식 오류 - 월 필드에 값 필요
- **상태**: ❌ 미해결
- **임시 조치**: EventBridge 규칙 비활성화
- **해결 방안**: 
  ```hcl
  # 수정 필요한 cron 표현식
  schedule_expression = "cron(0 0 ? * MON-FRI *)"  # 잘못된 형식
  # 올바른 형식 예시
  schedule_expression = "cron(0 0 ? * 2-6 *)"      # 월-금 (2=월요일, 6=금요일)
  ```

### 2. SNS 토픽 권한 부족
- **문제**: SNS 토픽 생성 권한 부족으로 CloudWatch 알람 비활성화
- **상태**: ⚠️ 비활성화
- **영향**: CloudWatch 알람 기능 사용 불가
- **해결 방안**: IAM 권한 추가 후 재배포 필요

### 3. DLM 백업 정책 권한 부족
- **문제**: Data Lifecycle Manager 정책 생성 권한 부족
- **상태**: ⚠️ 비활성화
- **영향**: EBS 자동 스냅샷 기능 사용 불가
- **임시 조치**: 수동 백업 권장
- **해결 방안**: IAM 권한 추가 후 재배포 필요

### 4. Cloud-init 스크립트 실패
- **문제**: Amazon Linux 2023에서 curl 패키지 충돌
- **상태**: ✅ 해결
- **원인**: 
  - Amazon Linux 2023에는 curl-minimal이 기본 설치됨
  - curl 패키지와 충돌 발생
- **해결**: 
  ```bash
  # 기존 코드 (문제 발생)
  sudo yum install -y curl
  
  # 수정된 코드 (해결)
  if ! command -v curl &> /dev/null; then
      sudo yum install -y curl || sudo yum install -y curl-minimal
  fi
  ```

### 5. DynamoDB 상태 잠금 테이블
- **문제**: DynamoDB 테이블 생성 권한 부족
- **상태**: ⚠️ 비활성화
- **영향**: Terraform 상태 동시 수정 방지 기능 사용 불가
- **임시 조치**: 단일 개발자 환경에서는 문제 없음
- **해결 방안**: IAM 권한 추가 후 backend 설정 업데이트

## 🔍 트러블슈팅

### Terraform 구성 오류 해결
```bash
# EC2 모듈 aws_region 변수 누락 오류
# modules/ec2/variables.tf에 aws_region 변수 추가

# SES 구성 오류
# reputation_tracking_enabled 속성 제거
# aws_ses_configuration_set_event_destination을 aws_sesv2_configuration_set_event_destination으로 변경
```

### S3 버킷이 삭제 대상으로 표시되는 경우
```bash
# Terraform 상태에서 S3 버킷 리소스 제거
terraform state rm aws_s3_bucket.terraform_state
terraform state rm aws_s3_bucket_versioning.terraform_state
terraform state rm aws_s3_bucket_server_side_encryption_configuration.terraform_state
terraform state rm aws_s3_bucket_public_access_block.terraform_state
```

### S3 버킷이 이미 존재하는 경우
```bash
# 기존 상태 가져오기
terraform import aws_s3_bucket.terraform_state workith-terraform-state
```

### 백엔드 재구성이 필요한 경우
```bash
# 강제 재구성
terraform init -reconfigure

# 백엔드 마이그레이션
terraform init -migrate-state
```

### EC2 키페어 오류
```bash
# 키페어 존재 확인
aws ec2 describe-key-pairs --key-names workith-mail-dev --region ap-northeast-2

# 키페어가 없는 경우 재생성
aws ec2 create-key-pair --key-name workith-mail-dev --region ap-northeast-2 --query 'KeyMaterial' --output text > ~/workith-mail-dev.pem
chmod 400 ~/workith-mail-dev.pem

# Parameter Store에 재업로드
aws ssm put-parameter --name "/workith/dev/ssh-key" --type "SecureString" --value "$(cat ~/workith-mail-dev.pem)" --region ap-northeast-2 --overwrite
```

### 상태 잠금 오류 (DynamoDB 사용 시)
```bash
# 강제 잠금 해제 (주의!)
terraform force-unlock <LOCK_ID>
```

## 📚 참고 문서

- [Terraform AWS Provider](https://registry.terraform.io/providers/hashicorp/aws/latest/docs)
- [Terraform Backend Configuration](https://www.terraform.io/docs/language/settings/backends/s3.html)
- [AWS SES Terraform Module](https://registry.terraform.io/modules/terraform-aws-modules/ses/aws/latest)

## 👥 담당자

- DevOps: Workith Mail Team
- 문의: admin@workith.com