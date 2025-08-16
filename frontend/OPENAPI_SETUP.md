# OpenAPI TypeScript 타입 자동 생성 설정 완료

React + TypeScript 프론트엔드 프로젝트에 OpenAPI 기반 타입 자동 생성 시스템이 성공적으로 구성되었습니다.

## 🎉 구성 완료 사항

### 1. 패키지 설치 ✅
- `openapi-typescript`: OpenAPI 스펙에서 TypeScript 타입 정의 생성
- `openapi-typescript-codegen`: API 클라이언트 코드 자동 생성

### 2. 스크립트 설정 ✅
package.json에 다음 스크립트가 추가되었습니다:

| 스크립트 | 설명 | 사용 시점 |
|---------|------|---------|
| `generate:types` | 타입 정의만 생성 | 타입만 필요한 경우 |
| `generate:client` | API 클라이언트만 생성 | 클라이언트만 필요한 경우 |
| `generate:api` | 타입 + 클라이언트 모두 생성 | 백엔드 실행 중 |
| `generate:api:file` | 파일 기반 타입 생성 | 오프라인 개발 |
| `update:openapi` | OpenAPI 스펙 파일 다운로드 | 스펙 업데이트 |
| `dev:generate` | 스펙 다운로드 + 타입 생성 | **권장 사용법** |

### 3. 디렉토리 구조 ✅
```
src/types/generated/
├── index.ts              # 📝 진입점 (수동 관리)
├── common.ts             # 📝 공통 타입 (수동 관리)  
├── README.md             # 📝 사용법 가이드
├── .gitkeep              # 📝 디렉토리 유지
├── schema.ts             # 🤖 자동 생성 (OpenAPI 스펙 타입)
├── services/             # 🤖 자동 생성 (API 서비스)
├── models/               # 🤖 자동 생성 (데이터 모델)
└── core/                 # 🤖 자동 생성 (클라이언트 코어)
```

### 4. 타입 안전 API 클라이언트 ✅
- `src/services/typedApiClient.ts`: 완전한 타입 안전성을 제공하는 API 클라이언트
- 기존 axios 인터셉터 및 인증 로직 유지
- 한글 에러 메시지 지원
- 페이지네이션 및 공통 응답 타입 처리

### 5. Git 관리 설정 ✅
- `.gitignore`에 자동 생성 파일들 제외 설정
- 수동 관리 파일들만 Git 추적
- OpenAPI 스펙 파일(openapi.json) 제외

## 🚀 사용법

### 즉시 사용 가능 (권장)
```bash
# 1. OpenAPI 스펙 다운로드 + 타입 생성
pnpm run dev:generate

# 2. 타입 안전 API 사용
import { typedApi, MessageDto } from '@/types/generated'

const messages = await typedApi.mail.getMessages()
```

### 개발 워크플로우
1. **백엔드 API 변경 시**
   ```bash
   pnpm run dev:generate
   ```

2. **프론트엔드에서 새 타입 사용**
   ```typescript
   import { typedApi, MessageDto, UserDto } from '@/types/generated'
   ```

3. **타입 안전한 API 호출**
   ```typescript
   // 완전한 타입 체크 지원
   const result: PageResponse<MessageDto> = await typedApi.mail.getMessages({
     page: 0,
     size: 20,
     sortBy: 'sentAt',
     sortDir: 'desc'
   })
   ```

## 📋 다음 단계

### 1. 백엔드 연동 테스트
```bash
# 백엔드 서버 실행 확인
curl http://localhost:8082/api-docs

# 타입 생성 테스트
pnpm run dev:generate
```

### 2. 기존 코드 마이그레이션
기존 `api.ts`에서 `typedApiClient.ts`로 점진적 마이그레이션:

```typescript
// 기존 코드
import { mailApi } from '@/services/api'
const messages = await mailApi.getMessages()

// 새로운 타입 안전 코드
import { typedApi } from '@/types/generated'
const messages = await typedApi.mail.getMessages()
```

### 3. 에러 처리 개선
```typescript
import { typedApi } from '@/types/generated'
import toast from 'react-hot-toast'

try {
  const result = await typedApi.mail.sendMessage(messageData)
  toast.success('메일이 성공적으로 전송되었습니다.')
} catch (error) {
  // 자동 한글 에러 메시지
  const errorMessage = typedApi.helper.handleError(error)
  toast.error(errorMessage)
}
```

### 4. 스토어 타입 안전성 개선
Zustand 스토어에서 생성된 타입 활용:

```typescript
import { create } from 'zustand'
import { MessageDto, PageResponse, typedApi } from '@/types/generated'

interface MailState {
  messages: PageResponse<MessageDto> | null
  // ... 완전한 타입 안전성
}
```

## 🔧 설정 파일 설명

### openapi.config.js
OpenAPI 타입 생성을 위한 설정 파일:
- 백엔드 API URL 설정
- 생성 옵션 및 형식 정의
- TypeScript 컴파일러 호환성 설정

### .gitignore 설정
자동 생성 파일들의 Git 관리 제외:
- `src/types/generated/services/` (자동 생성)
- `src/types/generated/models/` (자동 생성)
- `src/types/generated/core/` (자동 생성)
- `openapi.json` (임시 다운로드 파일)

## 💡 팁 & 베스트 프랙티스

### 1. 개발 중 자동 갱신
백엔드 API가 자주 변경되는 개발 단계에서는:
```bash
# 별칭 설정 (선택사항)
alias gen="pnpm run dev:generate"

# 간편하게 사용
gen
```

### 2. 타입 충돌 방지
기존 타입과 충돌을 방지하려면:
```typescript
// 네임스페이스 사용
import * as Generated from '@/types/generated'

const messages: Generated.PageResponse<Generated.MessageDto> = 
  await Generated.typedApi.mail.getMessages()
```

### 3. 환경별 설정
개발/프로덕션 환경별 API URL:
```bash
# .env.development
VITE_API_BASE_URL=http://localhost:8082

# .env.production  
VITE_API_BASE_URL=https://api.workith.com
```

## 🐛 문제 해결

### 일반적인 문제들
1. **백엔드 연결 실패**: `pnpm run dev:generate` 사용 (파일 기반)
2. **타입 import 오류**: TypeScript 서버 재시작
3. **캐시 문제**: `rm -rf src/types/generated/schema.ts` 후 재생성

### 도움말
- 상세 사용법: `src/types/generated/README.md`
- 백엔드 API 문서: http://localhost:8082/swagger-ui.html
- 프로젝트 문서: `/docs/03_guides/03_api_reference/`

## ✨ 혜택

이 설정으로 얻는 주요 혜택:

1. **완전한 타입 안전성**: 컴파일 타임 에러 검증
2. **자동 완성**: IDE에서 API 타입 자동 완성 지원  
3. **리팩토링 안전성**: 타입 변경 시 영향 범위 자동 추적
4. **문서 동기화**: API 문서와 코드의 자동 동기화
5. **개발 생산성**: 타입 관련 버그 사전 방지
6. **팀 협업**: 명확한 API 인터페이스 공유

OpenAPI 기반 타입 자동 생성 시스템 설정이 완료되었습니다! 🎉