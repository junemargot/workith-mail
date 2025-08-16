# AWS Dev 환경 비용 최적화 분석 (5명 사용자)

## 💰 최소 비용 아키텍처 옵션

### 🏆 Option 1: 단일 EC2 인스턴스 (최저 비용) 
**월 예상 비용: $30-40**

```
Route53 → EC2 t3.micro/t4g.small
          ├── Docker Compose
          ├── PostgreSQL (컨테이너)
          ├── Redis (컨테이너)
          ├── MinIO (컨테이너)
          ├── Backend (Spring Boot)
          ├── Frontend (React)
          └── Nginx (리버스 프록시)
```

#### 상세 비용 내역
- **EC2 t3.micro** (1 vCPU, 1GB RAM): ~$8/월
  - 또는 **t4g.small** (ARM, 2 vCPU, 2GB RAM): ~$12/월 (더 안정적)
- **EBS 볼륨** (30GB gp3): ~$3/월
- **Elastic IP**: ~$4/월
- **Route53**: ~$1/월
- **S3** (백업용, 10GB): ~$1/월
- **데이터 전송** (10GB): ~$1/월
- **CloudWatch** (기본 모니터링): 무료

**총계: ~$20-25/월**

#### 장점
- ✅ 가장 저렴한 옵션
- ✅ 모든 서비스가 한 서버에서 실행
- ✅ 관리가 단순함
- ✅ 로컬 개발환경과 유사

#### 단점
- ⚠️ 단일 장애점 (Single Point of Failure)
- ⚠️ 성능 제한 (5명은 충분)
- ⚠️ 수동 백업 필요

#### 최적화 팁
```yaml
# docker-compose.yml 메모리 제한 설정
services:
  postgres:
    mem_limit: 256m
  redis:
    mem_limit: 128m
  minio:
    mem_limit: 256m
  backend:
    mem_limit: 512m
```

---

### 💡 Option 2: EC2 + RDS (안정성 향상)
**월 예상 비용: $50-60**

```
Route53 → EC2 t3.small
          ├── Docker Compose
          ├── Backend
          ├── Frontend
          └── Nginx
          
RDS PostgreSQL (t3.micro, 단일 AZ)
S3 (파일 저장)
```

#### 상세 비용 내역
- **EC2 t3.small** (2 vCPU, 2GB RAM): ~$16/월
- **RDS t3.micro** (단일 AZ, 20GB): ~$15/월
- **S3** (50GB): ~$2/월
- **Route53**: ~$1/월
- **데이터 전송**: ~$2/월
- **백업**: ~$2/월

**총계: ~$38-45/월**

#### 장점
- ✅ 데이터베이스 자동 백업
- ✅ 더 안정적인 성능
- ✅ RDS 관리형 서비스 이점

#### 단점
- ⚠️ 비용 증가
- ⚠️ Redis는 여전히 EC2에서 실행

---

### 🚀 Option 3: ECS Fargate Spot (스팟 인스턴스)
**월 예상 비용: $40-50**

```
Route53 → ALB → ECS Fargate Spot
                 ├── Backend Task (0.25 vCPU, 0.5GB)
                 └── Frontend Task (0.25 vCPU, 0.5GB)
                 
RDS PostgreSQL (t3.micro, 단일 AZ)
ElastiCache Redis (t3.micro) - 선택사항
S3
```

#### 상세 비용 내역
- **Fargate Spot** (70% 할인):
  - Backend: ~$3/월
  - Frontend: ~$3/월
- **ALB**: ~$18/월 (최소 비용)
- **RDS t3.micro**: ~$15/월
- **S3**: ~$2/월
- **기타**: ~$3/월

**총계: ~$44/월**

#### 장점
- ✅ 완전 관리형
- ✅ 자동 스케일링 가능
- ✅ 스팟 인스턴스로 비용 절감

#### 단점
- ⚠️ ALB 고정 비용이 높음
- ⚠️ 스팟 인스턴스 중단 가능성

---

## 🎯 추천 솔루션: 하이브리드 접근

### 🌟 Dev 환경 최적 구성 (추천)
**월 예상 비용: $25-35**

```bash
# 평일 09:00-19:00만 실행 (10시간/일 × 22일 = 220시간/월)
# 전체 시간(730시간)의 30%만 실행
```

#### 구성
- **EC2 t4g.small** (ARM 기반, 2 vCPU, 2GB RAM)
- **모든 서비스 Docker Compose로 실행**
- **자동 시작/중지 스케줄링**
- **일일 S3 백업**

#### 실제 비용 계산
```
기본 비용: $40/월
실제 운영 시간: 30%
실제 비용: $40 × 0.3 = $12/월
+ 고정 비용 (Route53, S3 등): $5/월
총계: ~$17-20/월
```

#### 자동 시작/중지 Lambda 함수
```python
# Lambda 함수로 EC2 자동 관리
import boto3
from datetime import datetime
import pytz

def lambda_handler(event, context):
    ec2 = boto3.client('ec2', region_name='ap-northeast-2')
    kst = pytz.timezone('Asia/Seoul')
    current_hour = datetime.now(kst).hour
    current_day = datetime.now(kst).weekday()
    
    instance_id = 'i-xxxxx'  # 실제 인스턴스 ID
    
    # 평일 9-19시만 실행
    if current_day < 5 and 9 <= current_hour < 19:
        ec2.start_instances(InstanceIds=[instance_id])
        return "Instance started"
    else:
        ec2.stop_instances(InstanceIds=[instance_id])
        return "Instance stopped"
```

---

## 📊 비용 비교 표

| 구성 | 24/7 운영 | 평일 업무시간만 | 주요 특징 |
|------|-----------|----------------|-----------|
| **단일 EC2 (t3.micro)** | $20-25/월 | $8-10/월 | 최저 비용, 기본 성능 |
| **단일 EC2 (t4g.small)** | $30-35/월 | $12-15/월 | 안정적, ARM 기반 |
| **EC2 + RDS** | $50-60/월 | $25-30/월 | DB 안정성 |
| **ECS Fargate** | $80-100/월 | N/A | 완전 관리형 |
| **ECS Fargate Spot** | $40-50/월 | N/A | 비용 절감 |

---

## 🛠 추가 비용 절감 방법

### 1. AWS Free Tier 활용 (신규 계정)
- EC2 t2.micro: 750시간/월 무료 (1년)
- RDS t2.micro: 750시간/월 무료 (1년)
- S3: 5GB 무료
- 데이터 전송: 15GB/월 무료

### 2. Reserved Instance / Savings Plan
- 1년 약정 시 30% 할인
- 3년 약정 시 50% 할인

### 3. Spot Instance
- 최대 90% 할인
- Dev 환경에 적합

### 4. 비용 알림 설정
```bash
# AWS Budget 설정
aws budgets create-budget \
  --account-id 123456789012 \
  --budget "BudgetName=DevEnvironment,BudgetLimit={Amount=30,Unit=USD}" \
  --notifications-with-subscribers "Notification={NotificationType=ACTUAL,ComparisonOperator=GREATER_THAN,Threshold=80}"
```

---

## 💡 5명 사용자를 위한 최종 추천

### 🏆 최적 선택: 단일 EC2 t4g.small + 시간 기반 자동화

#### 구성
```yaml
# EC2 t4g.small (ARM 기반)
- vCPU: 2
- Memory: 2GB
- Storage: 30GB gp3
- OS: Amazon Linux 2023 (무료)

# Docker Compose 서비스
- PostgreSQL: 256MB 메모리
- Redis: 128MB 메모리  
- MinIO: 256MB 메모리
- Backend: 768MB 메모리
- Frontend: 256MB 메모리
- Nginx: 128MB 메모리
```

#### 예상 비용
- **24/7 운영**: ~$30/월
- **평일 업무시간만 (추천)**: ~$12-15/월
- **주말 포함 12시간/일**: ~$18-20/월

#### 성능
- 동시 사용자 5명: ✅ 충분
- 일일 요청 10,000건: ✅ 처리 가능
- 데이터베이스 크기 10GB: ✅ 충분
- 파일 저장 50GB: ✅ S3 활용

---

## 📝 구현 체크리스트

### Phase 1: 인프라 구성 (1일)
- [ ] AWS 계정 설정
- [ ] VPC 및 서브넷 구성
- [ ] EC2 인스턴스 생성
- [ ] Security Group 설정
- [ ] Elastic IP 할당

### Phase 2: 애플리케이션 배포 (1일)
- [ ] Docker & Docker Compose 설치
- [ ] 애플리케이션 Docker 이미지 빌드
- [ ] docker-compose.yml 수정
- [ ] Nginx 설정
- [ ] SSL 인증서 설정 (Let's Encrypt)

### Phase 3: 자동화 설정 (반일)
- [ ] Lambda 함수 생성 (시작/중지)
- [ ] CloudWatch Events 스케줄 설정
- [ ] 백업 자동화 스크립트
- [ ] 모니터링 대시보드 구성

### Phase 4: 도메인 연결 (반일)
- [ ] Route53 A 레코드 설정
- [ ] dev.workith.com 연결
- [ ] SSL 인증서 검증
- [ ] 헬스체크 설정

---

## 🎯 결론

**5명의 Dev 환경 사용자를 위한 최적 솔루션:**

1. **단일 EC2 t4g.small 인스턴스** 사용
2. **Docker Compose**로 모든 서비스 실행
3. **평일 업무시간만 자동 실행**
4. **월 비용: $12-15** (업무시간만) 또는 **$30** (24/7)

이 구성은:
- ✅ 비용 효율적
- ✅ 5명 사용자에게 충분한 성능
- ✅ 관리가 간단
- ✅ 로컬 개발환경과 유사
- ✅ 필요시 쉽게 확장 가능

**다음 단계:** Terraform 또는 CloudFormation 템플릿 작성하여 인프라 자동 구성