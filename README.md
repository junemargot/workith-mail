# Workith Mail

엔터프라이즈급 이메일 시스템 - 10,000명 사용자를 지원하는 안전하고 확장 가능한 클라우드 네이티브 아키텍처

## 📋 프로젝트 개요

**Workith Mail**은 기업 환경을 위한 종합적인 이메일 관리 시스템입니다. OAuth 2.0 인증, 실시간 메일 송수신, 고급 검색 기능을 제공하며 대규모 사용자를 지원할 수 있는 확장 가능한 아키텍처로 설계되었습니다.

### 주요 기능
- 🔐 **Google OAuth 2.0 인증** - 안전한 소셜 로그인
- 📧 **메일 송수신** - 실시간 이메일 관리
- 📁 **메일함 관리** - 사용자 정의 폴더 구조
- 🔍 **고급 검색** - 빠른 메일 검색
- 📎 **파일 첨부** - MinIO 기반 대용량 파일 지원
- 📊 **실시간 알림** - WebSocket 기반 푸시 알림

## 🚀 빠른 시작

### 사전 요구사항
- Java 17+
- Node.js 18+
- Docker & Docker Compose
- pnpm (패키지 매니저)

### 1. 저장소 클론
```bash
git clone https://github.com/your-org/workith-mail.git
cd workith-mail
```

### 2. 환경 설정
```bash
# 백엔드 환경 변수 설정
cp backend/.env.example backend/.env

# 프론트엔드 환경 변수 설정
cp frontend/.env.example frontend/.env
```

### 3. Docker 서비스 시작
```bash
docker-compose up -d
```

이 명령어로 다음 서비스들이 시작됩니다:
- PostgreSQL (5432)
- Redis (6379)
- MinIO (9000/9001)
- MailHog (1025/8025)
- pgAdmin (5050)

### 4. 백엔드 서버 실행
```bash
cd backend
./gradlew bootRun
```
백엔드 서버: http://localhost:8082

### 5. 프론트엔드 서버 실행
```bash
cd frontend
pnpm install
pnpm run dev
```
프론트엔드 서버: http://localhost:3001

## 🏗 기술 스택

### Backend
- **Java 17** + **Spring Boot 3.1**
- **Spring Security 6** (OAuth2 Client)
- **PostgreSQL 15** (메인 데이터베이스)
- **Redis 7** (세션 관리 & 캐싱)
- **Spring Data JPA** (데이터 접근)
- **MinIO** (S3 호환 객체 스토리지)
- **Swagger/OpenAPI 3.0** (API 문서화)

### Frontend
- **React 18** + **TypeScript**
- **Vite** (빌드 도구)
- **Tailwind CSS** (스타일링)
- **Zustand** (상태 관리)
- **Axios** (HTTP 클라이언트)
- **OpenAPI TypeScript** (타입 자동 생성)

### Infrastructure
- **Docker & Docker Compose** (로컬 개발)
- **Kubernetes** (프로덕션 배포 - Phase 2)
- **HAProxy** (MinIO 로드 밸런싱)

## 📚 API 문서

애플리케이션 실행 후 다음 URL에서 API 문서를 확인할 수 있습니다:

- **Swagger UI**: http://localhost:8082/swagger-ui.html
- **OpenAPI JSON**: http://localhost:8082/api-docs

### 주요 API 엔드포인트

#### 인증 API
- `GET /api/v1/oauth2/authorization/google` - Google OAuth2 로그인
- `POST /api/v1/auth/logout` - 로그아웃
- `GET /api/v1/auth/me` - 현재 사용자 정보
- `POST /api/v1/auth/refresh` - JWT 토큰 갱신

#### 메일 API
- `GET /api/v1/messages` - 메일 목록 조회
- `GET /api/v1/messages/{id}` - 메일 상세 조회
- `POST /api/v1/messages` - 메일 발송
- `DELETE /api/v1/messages/{id}` - 메일 삭제
- `PUT /api/v1/messages/{id}/read` - 읽음 표시

#### 메일함 API
- `GET /api/v1/mailboxes` - 메일함 목록
- `POST /api/v1/mailboxes` - 메일함 생성
- `PUT /api/v1/mailboxes/{id}` - 메일함 수정
- `DELETE /api/v1/mailboxes/{id}` - 메일함 삭제

## 🛠 개발 명령어

### Backend
```bash
# 테스트 실행
./gradlew test

# 빌드
./gradlew build

# 린트 검사
./gradlew checkstyleMain

# 데이터베이스 마이그레이션
./gradlew flywayMigrate
```

### Frontend
```bash
# 의존성 설치
pnpm install

# 개발 서버 실행
pnpm run dev

# 프로덕션 빌드
pnpm run build

# 테스트 실행
pnpm run test

# 린트 검사
pnpm run lint

# 타입 체크
pnpm run type-check

# OpenAPI 타입 생성
pnpm run generate:api
```

### Docker
```bash
# 모든 서비스 시작
docker-compose up -d

# 서비스 중지
docker-compose down

# 로그 확인
docker-compose logs -f

# 데이터 초기화
docker-compose down -v
```

## 🔧 환경 설정

### 백엔드 설정 (application.yml)
```yaml
spring:
  profiles:
    active: dev
  datasource:
    url: jdbc:postgresql://localhost:5432/mail_db
    username: mail_user
    password: mail_password
  redis:
    host: localhost
    port: 6379
```

### 프론트엔드 설정 (vite.config.ts)
```typescript
server: {
  port: 3001,
  proxy: {
    '/api': {
      target: 'http://localhost:8082',
      changeOrigin: true
    }
  }
}
```

## 📊 프로젝트 구조

```
workith-mail/
├── backend/                 # Spring Boot 백엔드
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/       # Java 소스 코드
│   │   │   └── resources/  # 설정 파일
│   │   └── test/           # 테스트 코드
│   └── build.gradle        # Gradle 빌드 설정
├── frontend/               # React 프론트엔드
│   ├── src/
│   │   ├── components/    # React 컴포넌트
│   │   ├── pages/         # 페이지 컴포넌트
│   │   ├── services/      # API 서비스
│   │   ├── stores/        # Zustand 스토어
│   │   └── types/         # TypeScript 타입
│   └── package.json       # npm 패키지 설정
├── docker-compose.yml      # Docker 구성
└── README.md              # 프로젝트 문서
```

## 🧪 테스트

### 단위 테스트
```bash
# 백엔드
cd backend && ./gradlew test

# 프론트엔드
cd frontend && pnpm run test
```

### 통합 테스트
```bash
# 백엔드
cd backend && ./gradlew integrationTest
```

### E2E 테스트 (Phase 2)
```bash
cd frontend && pnpm run test:e2e
```

## 📈 개발 로드맵

### Phase 1 (현재) - MVP
- ✅ OAuth2.0 Google 인증
- ✅ 기본 메일 송수신
- ✅ 메일함 관리
- ✅ 기본 검색 기능
- ✅ MinIO 파일 첨부

### Phase 2 - 확장
- ⏳ SAML 2.0 SSO 통합
- ⏳ Elasticsearch 고급 검색
- ⏳ ECM 시스템 통합
- ⏳ DRM 보안 강화
- ⏳ 모바일 앱 (Flutter)
- ⏳ Kubernetes 배포

### Phase 3 - 엔터프라이즈
- ⏳ 멀티테넌시 지원
- ⏳ 고급 분석 대시보드
- ⏳ AI 기반 스팸 필터링
- ⏳ 자동 분류 및 태깅
- ⏳ 대용량 첨부파일 지원 (100MB+)

## 🔒 보안

- JWT 기반 인증
- OAuth 2.0 소셜 로그인
- HTTPS 전송 암호화
- XSS/CSRF 보호
- SQL Injection 방지
- Rate Limiting
- 민감 정보 마스킹

## 🤝 기여하기

프로젝트에 기여하고 싶으시다면:

1. 저장소를 Fork합니다
2. 기능 브랜치를 생성합니다 (`git checkout -b feature/AmazingFeature`)
3. 변경사항을 커밋합니다 (`git commit -m 'Add some AmazingFeature'`)
4. 브랜치에 Push합니다 (`git push origin feature/AmazingFeature`)
5. Pull Request를 생성합니다

## 📝 라이선스

이 프로젝트는 MIT 라이선스 하에 배포됩니다. 자세한 내용은 [LICENSE](LICENSE) 파일을 참조하세요.

## 📞 문의

- 프로젝트 관리자: Workith Team
- 이메일: admin@workith.com
- 프로젝트 링크: [https://github.com/your-org/workith-mail](https://github.com/your-org/workith-mail)

## 🙏 감사의 말

이 프로젝트는 다음 오픈소스 프로젝트들의 도움으로 만들어졌습니다:
- Spring Boot
- React
- PostgreSQL
- Redis
- MinIO
- Docker

---

**Workith Mail** - 기업을 위한 차세대 이메일 솔루션 🚀