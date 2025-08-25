# GitHub Secrets 및 Variables 업데이트 가이드

## 최근 업데이트 (2025-08-19)

### AWS SES 자격증명 추가

AWS SES 이메일 서비스 사용을 위한 자격증명이 추가되었습니다.

## 필수 GitHub Secrets

### 1. AWS 관련 Secrets (새로 추가)
```yaml
AWS_ACCESS_KEY_ID: # AWS IAM 사용자 액세스 키
AWS_SECRET_ACCESS_KEY: # AWS IAM 사용자 시크릿 키
```

### 2. 기존 Secrets (유지)
```yaml
# 데이터베이스
DB_PASSWORD: # PostgreSQL 비밀번호

# Redis
REDIS_PASSWORD: # Redis 비밀번호

# MinIO
MINIO_ACCESS_KEY: # MinIO 액세스 키
MINIO_SECRET_KEY: # MinIO 시크릿 키

# JWT
JWT_SECRET: # JWT 토큰 서명용 시크릿 (최소 512비트)

# Google OAuth
GOOGLE_CLIENT_ID: # Google OAuth 클라이언트 ID
GOOGLE_CLIENT_SECRET: # Google OAuth 클라이언트 시크릿

# Grafana
GRAFANA_PASSWORD: # Grafana 관리자 비밀번호
```

## GitHub Variables

```yaml
# 환경 구분
ENVIRONMENT: dev

# 프로젝트 정보
PROJECT_NAME: workith-mail
AWS_REGION: ap-northeast-2
AWS_DEFAULT_REGION: ap-northeast-2

# 도메인 설정
DOMAIN_NAME: workith.com
SUBDOMAIN: dev

# EC2 설정
KEY_PAIR_NAME: workith-mail-dev
INSTANCE_TYPE: t4g.small

# Docker 설정
COMPOSE_PROJECT_NAME: workith-mail
COMPOSE_FILE: docker-compose.aws-dev.yml

# ECR 저장소
ECR_REPOSITORY_URL: 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/

# CORS 설정
CORS_ALLOWED_ORIGINS: https://dev.workith.com

# 프론트엔드 API 설정
VITE_API_BASE_URL: https://dev.workith.com/api/v1
VITE_WS_URL: wss://dev.workith.com/ws

# 성능 튜닝
JAVA_OPTS: -Xms256m -Xmx1024m -XX:+UseG1GC -XX:MaxGCPauseMillis=200

# Google OAuth 리다이렉트 URI
GOOGLE_REDIRECT_URI: https://dev.workith.com/login/oauth2/code/google
```

## 설정 방법

### 1. GitHub 저장소 접속
1. GitHub 저장소로 이동
2. Settings → Secrets and variables → Actions

### 2. Secrets 추가
1. "New repository secret" 클릭
2. Name과 Value 입력
3. "Add secret" 클릭

### 3. Variables 추가
1. "Variables" 탭 선택
2. "New repository variable" 클릭
3. Name과 Value 입력
4. "Add variable" 클릭

## AWS IAM 사용자 권한

AWS_ACCESS_KEY_ID와 AWS_SECRET_ACCESS_KEY를 생성할 IAM 사용자는 다음 권한이 필요합니다:

### 필수 권한
- **AmazonSESFullAccess** 또는 최소 권한:
  ```json
  {
    "Version": "2012-10-17",
    "Statement": [
      {
        "Effect": "Allow",
        "Action": [
          "ses:SendEmail",
          "ses:SendRawEmail",
          "ses:GetSendQuota",
          "ses:GetSendStatistics"
        ],
        "Resource": "*"
      }
    ]
  }
  ```

- **AmazonEC2ContainerRegistryPowerUser** (ECR 접근용)

## 주의사항

1. **보안 주의**:
   - Secrets는 절대 코드에 직접 포함하지 마세요
   - .env 파일을 Git에 커밋하지 마세요
   - 정기적으로 액세스 키 로테이션을 수행하세요

2. **환경별 분리**:
   - dev, staging, production 환경별로 별도의 Secrets 사용
   - 각 환경에 맞는 권한만 부여

3. **백업**:
   - Secrets는 한 번 저장하면 다시 볼 수 없으므로 안전한 곳에 백업
   - 비밀번호 관리 도구 사용 권장

## 트러블슈팅

### AWS SES 연결 실패
- AWS 자격증명이 올바르게 설정되었는지 확인
- IAM 사용자에게 SES 권한이 있는지 확인
- 리전 설정이 올바른지 확인 (ap-northeast-2)

### ECR 로그인 실패
- AWS 자격증명 확인
- ECR 저장소 URL이 올바른지 확인
- IAM 사용자에게 ECR 권한이 있는지 확인