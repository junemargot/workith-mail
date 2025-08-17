# Workith Mail 트러블슈팅 가이드

이 디렉토리는 Workith Mail 프로젝트의 운영 중 발생할 수 있는 다양한 문제들과 그 해결 방법을 문서화합니다.

## 📁 문서 구조

### 트러블슈팅 문서
- [`dev_server_troubleshooting_2025_08_18.md`](./dev_server_troubleshooting_2025_08_18.md) - 2025년 8월 18일 dev 서버 종합 트러블슈팅 가이드
- [`restart-server.md`](./restart-server.md) - 서버 재시작 관련 문제 해결

### 유틸리티 스크립트
프로젝트 루트의 `scripts/` 디렉토리에 위치:

#### 🚨 비상 복구 스크립트
```bash
# 모든 컨테이너 상태 확인 및 복구
./scripts/emergency_recovery.sh
```

#### 🏥 헬스체크 스크립트  
```bash
# 시스템 전체 상태 점검
./scripts/health_check.sh
```

## 🔧 일반적인 문제 해결 순서

### 1. 기본 진단
```bash
# 1단계: 헬스체크 실행
./scripts/health_check.sh

# 2단계: 컨테이너 상태 확인  
docker ps -a

# 3단계: 네트워크 연결 확인
curl -I https://dev.workith.com
curl -I http://localhost:3000
```

### 2. 서비스별 문제 해결

#### 🌐 HTTPS/Nginx 문제
```bash
# nginx 컨테이너 로그 확인
docker logs workith-mail-nginx --tail 20

# nginx 컨테이너 재시작
docker restart workith-mail-nginx

# SSL 인증서 확인
sudo certbot certificates
```

#### 📱 프론트엔드 문제
```bash
# 프론트엔드 컨테이너 로그 확인
docker logs workith-mail-frontend --tail 20

# 최신 이미지로 업데이트
docker pull 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-frontend:latest
docker restart workith-mail-frontend

# 로컬 빌드 및 배포
cd frontend
docker build -t workith-mail-frontend:latest .
```

#### 🔧 백엔드 문제
```bash
# 백엔드 헬스체크
curl http://localhost:8082/actuator/health

# 백엔드 컨테이너 재시작
docker restart workith-mail-backend

# 데이터베이스 연결 확인
docker exec -it workith-mail-postgres psql -U mail_user -d mail_db -c "SELECT 1;"
```

#### 💾 데이터베이스 문제
```bash
# PostgreSQL 상태 확인
docker exec -it workith-mail-postgres pg_isready

# 데이터베이스 재시작
docker restart workith-mail-postgres

# 디스크 공간 확인
docker exec -it workith-mail-postgres df -h
```

### 3. 시스템 리소스 문제

#### 💿 디스크 공간 부족
```bash
# 디스크 사용량 확인
df -h

# Docker 정리
docker system prune -f
docker image prune -f

# 로그 파일 정리
sudo journalctl --vacuum-time=7d
```

#### 🧠 메모리 부족
```bash
# 메모리 사용량 확인
free -h
docker stats --no-stream

# 불필요한 컨테이너 정리
docker container prune -f
```

## 🚨 비상 상황 대응

### 전체 서비스 다운
```bash
# 1. 비상 복구 스크립트 실행
./scripts/emergency_recovery.sh

# 2. 개별 컨테이너 강제 재시작
docker restart $(docker ps -aq)

# 3. Docker 서비스 재시작 (최후 수단)
sudo systemctl restart docker
```

### SSL 인증서 만료
```bash
# 인증서 갱신
sudo certbot renew --force-renewal

# nginx 컨테이너 재시작  
docker restart workith-mail-nginx
```

### ECR 접근 불가
```bash
# AWS 자격 증명 확인
aws sts get-caller-identity

# ECR 로그인 재시도
aws ecr get-login-password --region ap-northeast-2 | \
  docker login --username AWS --password-stdin \
  935827529759.dkr.ecr.ap-northeast-2.amazonaws.com
```

## 📞 에스컬레이션 기준

다음 상황에서는 개발팀에 즉시 연락:

1. **데이터 손실 위험**: 데이터베이스 연결 불가, 백업 실패
2. **보안 문제**: 무단 접근, SSL 인증서 만료, 취약점 발견
3. **비즈니스 임계**: 1시간 이상 서비스 중단
4. **복구 실패**: 비상 복구 스크립트로도 해결 안 됨

## 📋 모니터링 체크리스트

### 일일 점검 (자동화)
- [ ] 헬스체크 스크립트 실행
- [ ] SSL 인증서 만료일 확인 (30일 미만 시 알림)
- [ ] 디스크 사용량 확인 (80% 이상 시 알림)
- [ ] 백업 상태 확인

### 주간 점검
- [ ] Docker 이미지 정리
- [ ] 로그 파일 정리
- [ ] 보안 업데이트 확인
- [ ] 성능 메트릭 리뷰

### 월간 점검  
- [ ] ECR 이미지 정리 (90일 이상)
- [ ] SSL 인증서 갱신 테스트
- [ ] 전체 시스템 백업
- [ ] 재해복구 시나리오 테스트

## 🔗 관련 문서

- [배포 가이드](../../DEPLOYMENT_GUIDE.md)
- [시스템 아키텍처](../../01_planning/02_design/system_architecture.md)
- [AWS 인프라 문서](../../../terraform/README.md)

## 📝 트러블슈팅 리포트 템플릿

새로운 문제 발생 시 다음 템플릿을 사용하여 문서화:

```markdown
# 문제 제목 - YYYY-MM-DD

## 🔍 문제 개요
- **발생 시간**: 
- **영향도**: 
- **증상**: 

## 🕵️ 진단 과정
```bash
# 사용한 진단 명령어들
```

## 🛠️ 해결 과정
```bash
# 해결에 사용한 명령어들  
```

## ✅ 결과 확인
- [ ] 서비스 정상화
- [ ] 성능 정상화  
- [ ] 모니터링 정상화

## 📚 교훈 및 개선사항
- 근본 원인: 
- 예방 방법:
- 프로세스 개선:
```

이 가이드를 통해 신속하고 체계적인 문제 해결이 가능합니다.