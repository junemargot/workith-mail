# AWS Dev 환경 배포 요구사항

## 📋 배포 전 필요한 정보 수집

### 1. AWS 계정 정보
- [ ] **AWS 계정 ID**: _______________
- [ ] **리전 선택**: (예: ap-northeast-2 서울)
- [ ] **IAM 권한**: 배포를 위한 적절한 권한이 있는지 확인
- [ ] **AWS CLI 설정**: 로컬에 AWS CLI가 설치되고 인증되어 있는지

### 2. 도메인 설정 (Route53)
- [x] **도메인**: workith.com (이미 보유)
- [ ] **서브도메인 계획**:
  - `dev.workith.com` - Dev 환경 메인
  - `dev-api.workith.com` - Backend API
  - `dev-mail.workith.com` - Frontend

### 3. 애플리케이션 요구사항
- [ ] **예상 사용자 수**: Dev 환경에서 몇 명이 사용할 예정인가요?
- [ ] **트래픽 예상치**: 일일 요청 수는?
- [ ] **데이터 저장 용량**: 초기 필요 용량은?
- [ ] **파일 저장 용량**: MinIO/S3에 필요한 용량은?

### 4. 보안 요구사항
- [ ] **SSL 인증서**: AWS Certificate Manager 사용 예정?
- [ ] **VPN 필요 여부**: Dev 환경 접근 제한이 필요한가요?
- [ ] **IP 화이트리스트**: 특정 IP만 접근 가능하게 할 것인가?
- [ ] **민감 정보 관리**: AWS Secrets Manager or Parameter Store?

### 5. 비용 관련
- [ ] **월 예산**: Dev 환경 운영 예산은?
- [ ] **비용 최적화 우선순위**: 
  - 성능 우선?
  - 비용 절감 우선?
  - 균형?

## 🏗 권장 AWS 아키텍처 (Dev 환경)

### Option 1: ECS Fargate 기반 (권장) 💡
```
Route53 → ALB → ECS Fargate
                 ├── Backend Task (Spring Boot)
                 └── Frontend Task (React)
           
RDS PostgreSQL (t3.micro)
ElastiCache Redis (t3.micro)
S3 (파일 저장)
```

**예상 월 비용**: ~$150-200
- ECS Fargate: ~$50
- RDS: ~$30
- ElastiCache: ~$25
- ALB: ~$25
- S3 & 데이터 전송: ~$20

### Option 2: EC2 기반
```
Route53 → ALB → EC2 (t3.medium)
                 ├── Docker Compose
                 ├── Backend
                 ├── Frontend
                 └── Nginx
           
RDS PostgreSQL
ElastiCache Redis
S3
```

**예상 월 비용**: ~$100-150
- EC2: ~$40
- RDS: ~$30
- ElastiCache: ~$25
- 기타: ~$30

### Option 3: Elastic Beanstalk
```
Route53 → Elastic Beanstalk
          ├── Backend Environment
          └── Frontend Environment
           
RDS PostgreSQL
ElastiCache Redis
S3
```

**예상 월 비용**: ~$120-170
- 간단한 배포
- 자동 스케일링
- 관리 용이

## 📝 추가로 결정이 필요한 사항

### 1. CI/CD 파이프라인
- **GitHub Actions** → AWS 배포?
- **AWS CodePipeline** 사용?
- **GitLab CI/CD** 사용?

### 2. 모니터링
- **CloudWatch** 기본 모니터링?
- **Datadog** 같은 외부 서비스?
- **ELK Stack** 구축?

### 3. 백업 정책
- **RDS 자동 백업** 주기?
- **S3 버전 관리**?
- **재해 복구 계획**?

### 4. 스케일링 정책
- **Auto Scaling** 설정?
- **최소/최대 인스턴스** 수?
- **스케일링 지표**?

### 5. 환경 변수 및 시크릿
- **Google OAuth 클라이언트 ID/Secret**
- **JWT Secret Key**
- **Database 연결 정보**
- **Redis 연결 정보**
- **S3/MinIO 접근 키**

## 🚀 배포 준비 체크리스트

### Backend 준비
- [ ] Dockerfile 작성
- [ ] application-dev.yml 설정
- [ ] 환경변수 목록 정리
- [ ] 헬스체크 엔드포인트 구현
- [ ] 로깅 설정 (CloudWatch 연동)

### Frontend 준비
- [ ] 프로덕션 빌드 최적화
- [ ] 환경별 API URL 설정
- [ ] nginx.conf 작성
- [ ] Docker 이미지 준비

### 데이터베이스
- [ ] 스키마 마이그레이션 전략
- [ ] 초기 데이터 준비
- [ ] 연결 풀 설정
- [ ] 백업 정책 수립

### 파일 스토리지
- [ ] MinIO → S3 마이그레이션 계획
- [ ] 버킷 정책 설정
- [ ] CORS 설정
- [ ] CDN (CloudFront) 필요 여부

## 💡 Dev 환경 특별 고려사항

1. **비용 최적화**
   - 업무 시간에만 실행 (예: 평일 9AM-7PM)
   - 주말 자동 중지
   - Spot Instance 활용 고려

2. **접근 제어**
   - Basic Auth 또는 IP 제한
   - VPN 통한 접근
   - AWS WAF 규칙

3. **데이터 관리**
   - 테스트 데이터 자동 생성
   - 주기적 데이터 초기화
   - 민감 정보 마스킹

## 📊 의사결정이 필요한 질문들

1. **인프라 선택**
   - ECS Fargate vs EC2 vs Elastic Beanstalk?
   - Kubernetes (EKS)가 필요한가?

2. **데이터베이스**
   - RDS vs EC2에 직접 설치?
   - Aurora Serverless 고려?

3. **캐싱**
   - ElastiCache vs EC2에 Redis 직접 설치?
   - 캐시 레이어가 Dev에도 필요한가?

4. **파일 저장소**
   - S3 직접 사용 vs MinIO on EC2?
   - CloudFront CDN 필요?

5. **배포 방식**
   - Blue/Green 배포?
   - Rolling 배포?
   - Canary 배포?

6. **모니터링 수준**
   - 기본 CloudWatch만?
   - APM 툴 필요?
   - 로그 집계 필요?

## 🎯 다음 단계

위 정보를 제공해주시면:
1. 구체적인 AWS 아키텍처 다이어그램 작성
2. Terraform/CloudFormation 템플릿 생성
3. 배포 자동화 스크립트 작성
4. 환경별 설정 파일 준비
5. CI/CD 파이프라인 구성

---

**필요한 정보를 알려주시면 맞춤형 AWS Dev 환경 배포 계획을 수립하겠습니다!**