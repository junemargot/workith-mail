# 수동 Docker 빌드 및 배포 가이드

GitHub 무료 플랜의 private 리포지토리에서는 Environment protection rules를 사용할 수 없어, Docker 빌드와 배포를 별도의 수동 워크플로우로 분리했습니다.

## 워크플로우 구조

### 1. CI/CD Pipeline (자동 실행)
- **트리거**: PR, Push to main/develop
- **수행 작업**:
  - ✅ 코드 체크아웃
  - ✅ Backend/Frontend 빌드
  - ✅ 테스트 실행
  - ✅ 보안 스캔
  - ✅ 코드 동기화 (develop 브랜치만)
  - ❌ Docker 이미지 빌드 (제거됨)
  - ❌ 배포 (제거됨)

### 2. Docker Build & Deploy (수동 실행)
- **트리거**: 수동 (workflow_dispatch)
- **수행 작업**:
  - ✅ Docker 이미지 빌드
  - ✅ ECR 푸시
  - ✅ 선택적 자동 배포

## 사용 방법

### Step 1: CI/CD 파이프라인 확인
1. PR을 생성하거나 코드를 푸시하면 자동으로 CI/CD 파이프라인 실행
2. 빌드 및 테스트 결과 확인
3. 성공 시 Summary에서 다음 단계 안내 확인

### Step 2: Docker 이미지 빌드 (수동)
1. GitHub 리포지토리의 **Actions** 탭 접속
2. 왼쪽 메뉴에서 **"Docker Build & Deploy (Manual)"** 워크플로우 선택
3. **"Run workflow"** 버튼 클릭
4. 옵션 설정:
   ```
   - Branch: 빌드할 브랜치 선택 (develop/main)
   - 배포 환경: dev/staging/prod
   - Backend Docker 이미지 빌드: ✅ (필요시)
   - Frontend Docker 이미지 빌드: ✅ (필요시)
   - 빌드 후 자동 배포: ✅ (원하는 경우)
   - 버전 태그: v1.0.0 (선택사항, 비워두면 commit SHA 사용)
   ```
5. **"Run workflow"** 버튼 클릭하여 실행

### Step 3: 배포 확인
- 자동 배포를 선택한 경우: 배포 완료 확인
- 수동 배포가 필요한 경우: EC2에 SSH 접속하여 docker-compose up

## 워크플로우 실행 예시

### 개발 환경 배포
```yaml
Branch: develop
배포 환경: dev
Backend Docker 이미지 빌드: ✅
Frontend Docker 이미지 빌드: ✅
빌드 후 자동 배포: ✅
버전 태그: (비워둠)
```

### 운영 환경 배포
```yaml
Branch: main
배포 환경: prod
Backend Docker 이미지 빌드: ✅
Frontend Docker 이미지 빌드: ✅
빌드 후 자동 배포: ❌ (수동 배포 권장)
버전 태그: v1.0.0
```

### Frontend만 업데이트
```yaml
Branch: develop
배포 환경: dev
Backend Docker 이미지 빌드: ❌
Frontend Docker 이미지 빌드: ✅
빌드 후 자동 배포: ✅
버전 태그: (비워둠)
```

## 권한 관리

### 누가 실행할 수 있나요?
- 리포지토리에 **write 권한**이 있는 모든 사용자
- Organization 멤버
- Collaborator로 추가된 사용자

### 실행 이력 확인
- Actions 탭에서 모든 실행 이력 확인 가능
- 실행자, 시간, 선택한 옵션 등 모두 기록됨

## 장점
1. **무료 플랜에서도 사용 가능**: Environment protection rules 불필요
2. **유연한 제어**: 필요한 컴포넌트만 선택적 빌드
3. **명확한 책임**: 수동 실행으로 의도적인 배포만 수행
4. **감사 추적**: 모든 실행 이력이 GitHub Actions에 기록

## 주의사항
1. Docker 빌드는 비용이 발생할 수 있으므로 필요시에만 실행
2. 운영 환경 배포는 신중하게 진행
3. 버전 태그는 의미 있는 버전 관리를 위해 사용 권장

## 문제 해결

### Q: CI/CD는 성공했는데 Docker 이미지가 업데이트되지 않았어요
A: CI/CD 파이프라인은 코드 빌드와 테스트만 수행합니다. Docker 이미지 빌드는 수동 워크플로우를 실행해야 합니다.

### Q: 수동 워크플로우 실행 버튼이 보이지 않아요
A: 리포지토리에 write 권한이 있는지 확인하세요. read 권한만 있으면 실행할 수 없습니다.

### Q: 배포가 실패했어요
A: EC2 인스턴스 상태와 AWS 자격 증명을 확인하세요. Actions Secrets가 올바르게 설정되어 있어야 합니다.