# GitHub Actions Secrets & Variables 설정 가이드

## 개요

이 문서는 Workith Mail 프로젝트의 GitHub Actions CI/CD 파이프라인에서 사용하는 Secrets와 Variables 설정을 정리한 가이드입니다.

## GitHub Environments 설정

### 환경 구분
- **dev** - 개발 환경
- **prod** - 운영 환경

### Environment 생성 방법
1. GitHub 리포지토리 → Settings → Environments
2. "New environment" 클릭
3. 환경 이름 입력 (dev 또는 prod)
4. Protection rules 설정 (prod 환경에만)
   - Required reviewers 추가
   - Deployment branches: main 브랜치만 허용

## Repository Secrets (공통)

모든 환경에서 공통으로 사용하는 시크릿입니다.

### AWS 인증 정보
| Name | Description | Example | 필요 권한 |
|------|-------------|---------|-----------|
| `AWS_ACCESS_KEY_ID` | AWS 액세스 키 ID | `AKIA...` | EC2, ECR, SSM, SES |
| `AWS_SECRET_ACCESS_KEY` | AWS 시크릿 액세스 키 | `wJalr...` | EC2, ECR, SSM, SES |

⚠️ **중요**: GitHub Actions에서 사용하는 IAM 사용자는 다음 권한이 필요합니다:
- EC2: 인스턴스 시작/중지, 상태 확인
- ECR: Docker 이미지 푸시/풀
- SSM: Session Manager를 통한 원격 명령 실행
- SES: 이메일 서비스 설정 확인 (선택사항)

## Environment Secrets (환경별)

각 환경별로 다른 값을 가지는 시크릿입니다.

### dev 환경 Secrets

| Name | Description | Example | 참조 위치 |
|------|-------------|---------|----------|
| **OAuth2 설정** |
| `GOOGLE_CLIENT_ID` | Google OAuth2 클라이언트 ID | `123456789-xxx.apps.googleusercontent.com` | application-aws-dev.yml:57 |
| `GOOGLE_CLIENT_SECRET` | Google OAuth2 클라이언트 시크릿 | `GOCSPX-xxx` | application-aws-dev.yml:58 |
| **보안 설정** |
| `JWT_SECRET` | JWT 토큰 서명용 시크릿 키 (최소 256비트) | `your-256-bit-secret-key-here` | application-aws-dev.yml:151 |
| **데이터베이스** |
| `DB_PASSWORD` | PostgreSQL 데이터베이스 비밀번호 | `secure_password_dev_2024` | application-aws-dev.yml:13 |
| `REDIS_PASSWORD` | Redis 캐시 비밀번호 | `redis_dev_password_2024` | application-aws-dev.yml:43 |
| **스토리지** |
| `MINIO_ACCESS_KEY` | MinIO 액세스 키 | `workith_minio_dev` | application-aws-dev.yml:174 |
| `MINIO_SECRET_KEY` | MinIO 시크릿 키 | `workith_minio_secret_dev` | application-aws-dev.yml:175 |
| **모니터링** |
| `GRAFANA_PASSWORD` | Grafana 관리자 비밀번호 | `grafana_admin_dev` | terraform.yml:145 |
| **AWS SES 설정** |
| `AWS_SES_REGION` | AWS SES 리전 | `ap-northeast-2` | application-aws-dev.yml:204 |
| `AWS_SES_FROM_EMAIL` | SES 발신 이메일 주소 | `dev@workith.com` | application-aws-dev.yml:205 |

### prod 환경 Secrets

| Name | Description | Example | 참조 위치 |
|------|-------------|---------|----------|
| **OAuth2 설정** |
| `GOOGLE_CLIENT_ID` | Google OAuth2 클라이언트 ID (운영용) | `987654321-xxx.apps.googleusercontent.com` | application-aws-prod.yml:59 |
| `GOOGLE_CLIENT_SECRET` | Google OAuth2 클라이언트 시크릿 (운영용) | `GOCSPX-yyy` | application-aws-prod.yml:60 |
| **보안 설정** |
| `JWT_SECRET` | JWT 토큰 서명용 시크릿 키 (최소 512비트, 운영) | `your-512-bit-secret-key-for-production` | application-aws-prod.yml:153 |
| **데이터베이스** |
| `DB_PASSWORD` | PostgreSQL 데이터베이스 비밀번호 (운영) | `ultra_secure_prod_password_2024` | application-aws-prod.yml:13 |
| `REDIS_PASSWORD` | Redis 캐시 비밀번호 (운영) | `redis_prod_password_2024` | application-aws-prod.yml:45 |
| **스토리지** |
| `MINIO_ACCESS_KEY` | MinIO 액세스 키 (운영) | `workith_minio_prod` | application-aws-prod.yml:175 |
| `MINIO_SECRET_KEY` | MinIO 시크릿 키 (운영) | `workith_minio_secret_prod` | application-aws-prod.yml:176 |
| **모니터링** |
| `GRAFANA_PASSWORD` | Grafana 관리자 비밀번호 (운영) | `grafana_admin_prod` | terraform.yml:145 |
| **AWS SES 설정** |
| `AWS_SES_REGION` | AWS SES 리전 (운영) | `ap-northeast-2` | application-aws-prod.yml:215 |
| `AWS_SES_FROM_EMAIL` | SES 발신 이메일 주소 (운영) | `noreply@workith.com` | application-aws-prod.yml:216 |
| `AWS_SES_BOUNCE_EMAIL` | SES 반송 메일 알림 주소 | `admin@workith.com` | application-aws-prod.yml:228 |
| `AWS_SES_COMPLAINT_EMAIL` | SES 불만 제기 알림 주소 | `admin@workith.com` | application-aws-prod.yml:229 |

## Environment Variables (환경별)

각 환경별로 다른 값을 가지는 일반 변수입니다. (민감하지 않은 정보)

### dev 환경 Variables

| Name | Description | Value |
|------|-------------|-------|
| `ENVIRONMENT` | 환경 구분 | `dev` |
| `DOMAIN_NAME` | 도메인 이름 | `workith.com` |
| `SUBDOMAIN` | 서브도메인 | `dev` |
| `INSTANCE_TYPE` | EC2 인스턴스 타입 | `t4g.small` |
| `KEY_PAIR_NAME` | SSH 키페어 이름 | `workith-mail-dev` |

### prod 환경 Variables

| Name | Description | Value |
|------|-------------|-------|
| `ENVIRONMENT` | 환경 구분 | `prod` |
| `DOMAIN_NAME` | 도메인 이름 | `workith.com` |
| `SUBDOMAIN` | 서브도메인 | `www` 또는 비워둠 |
| `INSTANCE_TYPE` | EC2 인스턴스 타입 | `t4g.medium` |
| `KEY_PAIR_NAME` | SSH 키페어 이름 | `workith-mail-prod` |

## 설정 방법

### 1. Repository Secrets 설정
```bash
# GitHub UI에서 설정
Settings → Secrets and variables → Actions → New repository secret

# 또는 GitHub CLI 사용
gh secret set AWS_ACCESS_KEY_ID --body "AKIA..."
gh secret set AWS_SECRET_ACCESS_KEY --body "wJalr..."
```

### 2. Environment Secrets 설정
```bash
# GitHub UI에서 설정
Settings → Environments → [환경 선택] → Add secret

# 또는 GitHub CLI 사용 (환경 지정)
gh secret set GOOGLE_CLIENT_ID --env dev --body "123456..."
gh secret set GOOGLE_CLIENT_SECRET --env dev --body "GOCSPX-..."
```

### 3. Environment Variables 설정
```bash
# GitHub UI에서 설정
Settings → Environments → [환경 선택] → Add variable

# 또는 GitHub CLI 사용
gh variable set ENVIRONMENT --env dev --body "dev"
gh variable set DOMAIN_NAME --env dev --body "workith.com"
```

## 보안 주의사항

### 시크릿 생성 가이드

1. **JWT Secret 생성**
   ```bash
   # 안전한 JWT Secret 생성 (최소 256비트)
   openssl rand -base64 32
   ```

2. **데이터베이스 비밀번호 생성**
   ```bash
   # 강력한 비밀번호 생성
   openssl rand -base64 24 | tr -d "=+/" | cut -c1-20
   ```

3. **MinIO 키 생성**
   ```bash
   # MinIO Access Key (최소 3자, 최대 20자)
   echo "workith_minio_$(date +%Y%m%d)"
   
   # MinIO Secret Key (최소 8자, 최대 40자)
   openssl rand -base64 30 | tr -d "=+/" | cut -c1-32
   ```

### 보안 체크리스트

- [ ] 모든 시크릿은 충분히 복잡하고 긴 값 사용
- [ ] prod 환경과 dev 환경의 시크릿은 반드시 다른 값 사용
- [ ] JWT Secret은 최소 256비트 이상
- [ ] 데이터베이스 비밀번호는 특수문자 포함 20자 이상
- [ ] Google OAuth 클라이언트는 환경별로 다른 앱 등록
- [ ] prod 환경은 Required reviewers 설정 필수
- [ ] 시크릿 로테이션 주기 설정 (3개월 권장)

## 검증 방법

### 1. Secrets 설정 확인
```bash
# GitHub CLI로 시크릿 목록 확인
gh secret list
gh secret list --env dev
gh secret list --env prod
```

### 2. Variables 설정 확인
```bash
# GitHub CLI로 변수 목록 확인
gh variable list
gh variable list --env dev
gh variable list --env prod
```

### 3. Workflow 실행 테스트
```bash
# 수동으로 워크플로우 실행하여 테스트
gh workflow run ci-cd.yml --ref develop
gh workflow run terraform.yml --ref main -f terraform_action=plan -f environment=dev
```

## 문제 해결

### 일반적인 오류와 해결 방법

1. **"Error: secret not found"**
   - 해당 환경의 시크릿이 설정되어 있는지 확인
   - 환경 이름이 정확한지 확인 (dev, prod)

2. **"Error: AWS credentials not configured"**
   - AWS_ACCESS_KEY_ID와 AWS_SECRET_ACCESS_KEY 확인
   - IAM 권한이 충분한지 확인

3. **"OAuth2 redirect mismatch"**
   - Google Cloud Console에서 리다이렉트 URI 확인
   - dev: `https://dev.workith.com/oauth2/callback/google`
   - prod: `https://workith.com/oauth2/callback/google`

4. **"SES sending failed"**
   - AWS SES 리전이 올바른지 확인
   - 개발 환경: Sandbox 모드에서 수신자 이메일 검증 필요
   - 운영 환경: 도메인 검증 및 DKIM 설정 확인
   - IAM 권한에 `ses:SendEmail`, `ses:SendRawEmail` 포함 확인

## 참고 링크

- [GitHub Encrypted Secrets](https://docs.github.com/en/actions/security-guides/encrypted-secrets)
- [GitHub Environments](https://docs.github.com/en/actions/deployment/targeting-different-environments/using-environments-for-deployment)
- [Google OAuth2 설정](https://console.cloud.google.com/apis/credentials)
- [AWS IAM 콘솔](https://console.aws.amazon.com/iam)