# 📚 Workith Mail AWS Dev 환경 배포 가이드

## 🎯 빠른 시작 체크리스트

### Step 1: AWS 계정 준비 (30분)
```bash
# AWS CLI 설치 확인
aws --version

# AWS 계정 설정
aws configure
# AWS Access Key ID: [YOUR_KEY]
# AWS Secret Access Key: [YOUR_SECRET]
# Default region: ap-northeast-2
# Default output format: json
```

### Step 2: GitHub Secrets 설정 (10분)
GitHub 저장소 → Settings → Secrets and variables → Actions

필수 시크릿:
```
AWS_ACCESS_KEY_ID
AWS_SECRET_ACCESS_KEY
AWS_REGION=ap-northeast-2
EC2_HOST=dev.workith.com
EC2_USERNAME=ec2-user
EC2_SSH_KEY=(EC2 인스턴스 SSH 키)
DOCKER_HUB_USERNAME=(선택사항)
DOCKER_HUB_TOKEN=(선택사항)
```

### Step 3: Terraform으로 인프라 배포 (20분)
```bash
cd terraform

# Terraform 초기화
terraform init

# 배포 계획 확인
terraform plan

# 인프라 배포
terraform apply -auto-approve

# 출력값 저장 (EC2 IP, Lambda ARN 등)
terraform output > ../aws-resources.txt
```

### Step 4: EC2 인스턴스 초기 설정 (15분)
```bash
# SSH 접속
ssh -i ~/.ssh/workith-dev.pem ec2-user@[EC2_PUBLIC_IP]

# 서버 설정 스크립트 실행
curl -o setup.sh https://raw.githubusercontent.com/your-repo/workith-mail/main/scripts/deployment/setup-server.sh
chmod +x setup.sh
./setup.sh
```

### Step 5: Route53 DNS 설정 (5분)
1. AWS Console → Route53
2. Hosted Zone: workith.com
3. A 레코드 생성:
   - Name: dev
   - Type: A
   - Value: [EC2_ELASTIC_IP]

### Step 6: 첫 배포 실행 (10분)
```bash
# GitHub Actions 수동 트리거
# 또는 main 브랜치에 push

git add .
git commit -m "feat: AWS Dev 환경 배포 설정"
git push origin main
```

## 📋 상세 배포 절차

### 1️⃣ 사전 준비사항

#### 필수 도구 설치
```bash
# macOS
brew install awscli terraform

# Linux
curl "https://awscli.amazonaws.com/awscli-exe-linux-x86_64.zip" -o "awscliv2.zip"
unzip awscliv2.zip
sudo ./aws/install

# Terraform
wget https://releases.hashicorp.com/terraform/1.5.0/terraform_1.5.0_linux_amd64.zip
unzip terraform_1.5.0_linux_amd64.zip
sudo mv terraform /usr/local/bin/
```

#### AWS IAM 권한 설정
필요한 최소 권한:
- EC2FullAccess
- VPCFullAccess
- IAMFullAccess (Lambda 역할 생성용)
- LambdaFullAccess
- CloudWatchEventsFullAccess
- Route53FullAccess
- S3FullAccess

### 2️⃣ 인프라 배포

#### Terraform 변수 설정
`terraform/terraform.tfvars` 생성:
```hcl
project_name = "workith-mail"
environment  = "dev"
region       = "ap-northeast-2"
instance_type = "t4g.small"
key_name     = "workith-dev"
domain_name  = "dev.workith.com"
```

#### SSH 키 페어 생성
```bash
# AWS Console에서 생성 또는 CLI 사용
aws ec2 create-key-pair \
  --key-name workith-dev \
  --query 'KeyMaterial' \
  --output text > ~/.ssh/workith-dev.pem

chmod 400 ~/.ssh/workith-dev.pem
```

### 3️⃣ 애플리케이션 배포

#### Docker 이미지 빌드 및 푸시
```bash
# Backend
cd backend
docker build -t workith-mail-backend:dev .
docker tag workith-mail-backend:dev [ECR_URI]/workith-mail-backend:dev
docker push [ECR_URI]/workith-mail-backend:dev

# Frontend
cd ../frontend
docker build -t workith-mail-frontend:dev .
docker tag workith-mail-frontend:dev [ECR_URI]/workith-mail-frontend:dev
docker push [ECR_URI]/workith-mail-frontend:dev
```

#### EC2에서 컨테이너 실행
```bash
# SSH 접속
ssh -i ~/.ssh/workith-dev.pem ec2-user@dev.workith.com

# 환경 변수 설정
sudo nano /home/ec2-user/workith-mail/.env

# Docker Compose 실행
cd /home/ec2-user/workith-mail
docker-compose -f docker-compose.aws.yml up -d

# 로그 확인
docker-compose logs -f
```

### 4️⃣ SSL 인증서 설정

```bash
# Let's Encrypt SSL 인증서 발급
sudo docker run -it --rm \
  -v /etc/letsencrypt:/etc/letsencrypt \
  -v /var/lib/letsencrypt:/var/lib/letsencrypt \
  -p 80:80 \
  certbot/certbot certonly \
  --standalone \
  -d dev.workith.com \
  --email admin@workith.com \
  --agree-tos \
  --non-interactive

# nginx 재시작
docker-compose restart nginx
```

### 5️⃣ 모니터링 설정

#### CloudWatch 대시보드 생성
```bash
aws cloudwatch put-dashboard \
  --dashboard-name WorkithMailDev \
  --dashboard-body file://cloudwatch-dashboard.json
```

#### 알림 설정
```bash
# CPU 사용률 80% 이상 알림
aws cloudwatch put-metric-alarm \
  --alarm-name workith-mail-cpu-high \
  --alarm-description "Alert when CPU exceeds 80%" \
  --metric-name CPUUtilization \
  --namespace AWS/EC2 \
  --statistic Average \
  --period 300 \
  --threshold 80 \
  --comparison-operator GreaterThanThreshold
```

## 🔧 운영 관리

### 일일 운영 작업

#### 헬스체크
```bash
# 서비스 상태 확인
curl https://dev.workith.com/api/v1/health

# 컨테이너 상태 확인
ssh -i ~/.ssh/workith-dev.pem ec2-user@dev.workith.com \
  "docker-compose -f /home/ec2-user/workith-mail/docker-compose.aws.yml ps"
```

#### 로그 확인
```bash
# 실시간 로그
ssh -i ~/.ssh/workith-dev.pem ec2-user@dev.workith.com \
  "docker-compose -f /home/ec2-user/workith-mail/docker-compose.aws.yml logs -f --tail=100"

# 특정 서비스 로그
ssh -i ~/.ssh/workith-dev.pem ec2-user@dev.workith.com \
  "docker logs workith-mail-backend --tail=100"
```

### 백업 및 복구

#### 데이터베이스 백업
```bash
# 수동 백업
ssh -i ~/.ssh/workith-dev.pem ec2-user@dev.workith.com
docker exec workith-mail-postgres pg_dump -U mail_user mail_db > backup_$(date +%Y%m%d).sql

# S3 업로드
aws s3 cp backup_$(date +%Y%m%d).sql s3://workith-mail-backups/dev/
```

#### 복구
```bash
# 백업 파일 다운로드
aws s3 cp s3://workith-mail-backups/dev/backup_20240315.sql .

# 데이터베이스 복구
docker exec -i workith-mail-postgres psql -U mail_user mail_db < backup_20240315.sql
```

## 🚨 트러블슈팅

### 일반적인 문제 해결

#### 1. EC2 인스턴스 접속 불가
```bash
# Security Group 확인
aws ec2 describe-security-groups --group-ids sg-xxxxx

# SSH 포트 (22) 열기
aws ec2 authorize-security-group-ingress \
  --group-id sg-xxxxx \
  --protocol tcp \
  --port 22 \
  --cidr YOUR_IP/32
```

#### 2. Docker Compose 실행 실패
```bash
# 디스크 공간 확인
df -h

# Docker 정리
docker system prune -a

# 로그 확인
journalctl -u docker -n 100
```

#### 3. 메모리 부족
```bash
# 메모리 사용량 확인
free -h

# Swap 추가
sudo dd if=/dev/zero of=/swapfile bs=1G count=2
sudo chmod 600 /swapfile
sudo mkswap /swapfile
sudo swapon /swapfile
```

#### 4. SSL 인증서 갱신 실패
```bash
# 수동 갱신
docker-compose stop nginx
sudo certbot renew
docker-compose start nginx
```

## 📊 비용 모니터링

### 예상 비용 확인
```bash
# 현재 월 비용 확인
aws ce get-cost-and-usage \
  --time-period Start=2024-03-01,End=2024-03-31 \
  --granularity MONTHLY \
  --metrics "UnblendedCost" \
  --group-by Type=DIMENSION,Key=SERVICE
```

### 비용 알림 설정
```bash
aws budgets create-budget \
  --account-id 123456789012 \
  --budget file://budget.json \
  --notifications-with-subscribers file://notifications.json
```

## 🔄 업데이트 및 롤백

### 애플리케이션 업데이트
```bash
# 새 버전 배포
git tag -a v1.0.1 -m "Release v1.0.1"
git push origin v1.0.1

# GitHub Actions가 자동으로 배포 실행
```

### 롤백
```bash
# 이전 버전으로 롤백
ssh -i ~/.ssh/workith-dev.pem ec2-user@dev.workith.com
cd /home/ec2-user/workith-mail
docker-compose down
docker-compose -f docker-compose.aws.yml.backup up -d
```

## 📝 체크리스트

### 배포 전
- [ ] AWS 계정 및 권한 확인
- [ ] GitHub Secrets 설정
- [ ] 도메인 준비 (dev.workith.com)
- [ ] SSH 키 페어 생성

### 배포 중
- [ ] Terraform 인프라 배포
- [ ] EC2 인스턴스 설정
- [ ] Docker 이미지 빌드 및 배포
- [ ] SSL 인증서 설정

### 배포 후
- [ ] 헬스체크 확인
- [ ] 모니터링 대시보드 설정
- [ ] 백업 자동화 확인
- [ ] Lambda 스케줄 동작 확인

## 🆘 지원 및 문의

- **문제 발생 시**: GitHub Issues에 등록
- **긴급 지원**: admin@workith.com
- **문서**: https://github.com/your-org/workith-mail/wiki

---

**Last Updated**: 2024-03-15
**Version**: 1.0.0