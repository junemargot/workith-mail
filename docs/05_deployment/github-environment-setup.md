# GitHub Environment 설정 가이드 (유료 플랜용)

## Docker 빌드 수동 승인 환경 설정

CI/CD 파이프라인에서 Docker 이미지 빌드 전 수동 승인을 받기 위한 GitHub Environment 설정 방법입니다.

### 1. GitHub 리포지토리 설정 접근
1. GitHub 리포지토리 페이지 접속
2. Settings 탭 클릭
3. 왼쪽 메뉴에서 **Environments** 클릭

### 2. Environment 생성
1. **New environment** 버튼 클릭
2. Name: `docker-build-approval` 입력
3. **Configure environment** 클릭

### 3. 보호 규칙 설정
Environment 설정 페이지에서:

1. **Environment protection rules** 섹션
   - ✅ **Required reviewers** 체크
   - 승인자 추가 (최소 1명, 최대 6명까지 가능)
   - 본인을 포함하거나 팀 멤버 지정

2. **Deployment branches** 섹션
   - **Selected branches** 선택 (권장)
   - **Add deployment branch rule** 클릭
   - 다음 브랜치 패턴 추가:
     - `main`
     - `develop`
     - `release/*`

3. **Save protection rules** 클릭

### 4. 추가 Environment 설정 (선택사항)

#### Dev 환경 (이미 설정된 경우 스킵)
- Name: `dev`
- Protection rules: 필요시 설정
- Deployment branches: `develop`

#### Prod 환경 (이미 설정된 경우 스킵)
- Name: `prod`
- Protection rules: Required reviewers 설정
- Deployment branches: `main`

## 사용 방법

### 워크플로우 실행 시
1. 빌드 및 테스트가 완료되면 **"Docker 빌드 승인 대기"** 단계에서 일시 정지
2. GitHub Actions 페이지에서 **"Review deployments"** 버튼 표시
3. 승인자가 리뷰 후 승인/거부 결정
4. 승인 시 Docker 이미지 빌드 진행

### 승인 알림
- 승인 대기 중일 때 지정된 승인자에게 이메일 알림 발송
- GitHub 모바일 앱에서도 승인 가능

## 주의사항
- Environment 이름은 워크플로우 파일과 정확히 일치해야 함 (`docker-build-approval`)
- 승인자는 리포지토리 write 권한 필요
- PR 작성자는 자신의 PR을 승인할 수 없음 (GitHub 정책)

## 문제 해결
### 승인 요청이 표시되지 않는 경우
- Environment 이름 확인
- 브랜치 보호 규칙 확인
- 승인자 권한 확인

### 자동으로 승인되는 경우
- Required reviewers가 체크되어 있는지 확인
- 승인자가 최소 1명 이상 지정되어 있는지 확인