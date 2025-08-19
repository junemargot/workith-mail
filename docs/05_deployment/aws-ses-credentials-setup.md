# AWS SES 자격증명 설정 가이드

## 문제 상황
백엔드 서버에서 AWS SES 클라이언트 초기화 실패:
```
AWS SES 연결에 실패했습니다. 인증 정보와 권한을 확인하세요: Unable to load credentials
```

## 해결 완료 (2025-08-19)

### 적용된 해결 방법
1. EC2 서버 .env 파일에 AWS 자격증명 추가
2. docker-compose.aws-dev.yml에 환경변수 전달 설정 추가
3. 백엔드 컨테이너 재시작

### 설정 내용
- **AWS_ACCESS_KEY_ID**: GitHub Secrets에서 관리
- **AWS_SECRET_ACCESS_KEY**: GitHub Secrets에서 관리
- **AWS_DEFAULT_REGION**: ap-northeast-2

## 해결 방법

### 방법 1: EC2 IAM 역할 설정 (권장)

1. AWS 콘솔에서 IAM 역할 생성:
   - 역할 이름: `workith-mail-ec2-role`
   - 신뢰할 수 있는 엔터티: EC2
   - 필요한 정책:
     - `AmazonSESFullAccess` (또는 커스텀 SES 정책)
     - `AmazonEC2ContainerRegistryReadOnly` (ECR 접근용)

2. EC2 인스턴스에 역할 연결:
   - EC2 콘솔 → 인스턴스 선택
   - 작업 → 보안 → IAM 역할 수정
   - 생성한 역할 선택

### 방법 2: 환경 변수 설정 (임시)

1. EC2 서버의 .env 파일에 추가:
```bash
ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@43.200.102.221

# .env 파일 수정
sudo vi /opt/workith-mail/.env

# 다음 내용 추가
AWS_ACCESS_KEY_ID=your-access-key-id
AWS_SECRET_ACCESS_KEY=your-secret-access-key
AWS_DEFAULT_REGION=ap-northeast-2
```

2. Docker Compose 재시작:
```bash
cd /opt/workith-mail
sudo docker-compose -f docker-compose.aws-dev.yml down
sudo docker-compose -f docker-compose.aws-dev.yml up -d
```

### 방법 3: GitHub Secrets 활용

1. GitHub 저장소 Settings → Secrets and variables → Actions
2. 다음 시크릿 추가:
   - `AWS_ACCESS_KEY_ID`
   - `AWS_SECRET_ACCESS_KEY`

3. 배포 워크플로우에서 .env 파일 생성 시 포함

## SES 권한 정책 예시

최소 권한 정책:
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

## 확인 방법

1. 백엔드 로그 확인:
```bash
sudo docker-compose -f docker-compose.aws-dev.yml logs backend --tail 50
```

2. SES 연결 테스트:
```bash
aws ses get-send-quota --region ap-northeast-2
```

## 주의사항

- **절대 자격증명을 Git에 커밋하지 마세요**
- IAM 역할 사용이 가장 안전한 방법입니다
- 프로덕션 환경에서는 최소 권한 원칙을 적용하세요