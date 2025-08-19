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
src/
├── services/
│   ├── apiClient.ts      # 📝 Axios 인스턴스 및 인터셉터 설정
│   └── api/
│       ├── index.ts      # 📝 통합 API 서비스 (타입 안전)
│       ├── authApi.ts    # 📝 인증 관련 API
│       ├── mailApi.ts    # 📝 메일 관련 API
│       ├── attachmentApi.ts # 📝 첨부파일 API
│       └── ...           # 📝 기타 API 서비스들
└── types/generated/
    ├── index.ts          # 📝 진입점 (수동 관리)
    ├── common.ts         # 📝 공통 타입 (수동 관리)  
    ├── README.md         # 📝 사용법 가이드
    ├── .gitkeep          # 📝 디렉토리 유지
    ├── schema.ts         # 🤖 자동 생성 (OpenAPI 스펙 타입)
    ├── services/         # 🤖 자동 생성 (API 서비스)
    ├── models/           # 🤖 자동 생성 (데이터 모델)
    └── core/             # 🤖 자동 생성 (클라이언트 코어)
```

### 4. 타입 안전 API 클라이언트 ✅

#### 현재 아키텍처
- **`src/services/apiClient.ts`**: Axios 인스턴스 생성 및 인터셉터 설정
  - JWT 토큰 자동 추가
  - 401 에러 시 토큰 자동 갱신
  - 전역 에러 처리
  
- **`src/services/api/index.ts`**: 통합 API 서비스 제공
  - 완전한 타입 안전성
  - OpenAPI 스펙 기반 자동 생성 타입 사용
  - 한글 에러 메시지 지원
  - 모든 API 엔드포인트 중앙 관리

#### ⚠️ 중요: typedApiClient.ts 파일 삭제됨
- `typedApiClient.ts` 파일은 deprecated되어 삭제되었습니다
- 대신 `src/services/api/index.ts`의 통합 API를 사용하세요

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
import api from '@/services/api'
import type { MessageDto } from '@/types/generated/models'

const messages = await api.mail.getMessages()
```

### 개발 워크플로우
1. **백엔드 API 변경 시**
   ```bash
   pnpm run dev:generate
   ```

2. **프론트엔드에서 새 타입 사용**
   ```typescript
   import api from '@/services/api'
   import type { MessageDto, UserDto } from '@/types/generated/models'
   ```

3. **타입 안전한 API 호출**
   ```typescript
   // 완전한 타입 체크 지원
   const result = await api.mail.getMessages({
     mailboxId: 'inbox-id',
     page: 0,
     size: 20
   })
   
   // 타입이 자동으로 추론됨
   result.content.forEach((message: MessageDto) => {
     console.log(message.subject)
   })
   ```

## 📋 API 사용 예시

### 1. 인증 API
```typescript
import api from '@/services/api'

// Google OAuth 로그인
api.auth.initiateGoogleLogin()

// Mock 로그인 (개발용)
const tokenInfo = await api.auth.mockLogin({
  email: 'test@example.com',
  name: 'Test User'
})

// 사용자 정보 조회
const user = await api.auth.getMe()

// 로그아웃
await api.auth.logout()
```

### 2. 메일 API
```typescript
import api from '@/services/api'

// 메일함 목록 조회
const mailboxes = await api.mail.getMailboxes()

// 메일 목록 조회
const messages = await api.mail.getMessages({
  mailboxId: 'inbox-id',
  page: 0,
  size: 20
})

// 메일 전송
await api.mail.sendMessage({
  subject: '제목',
  toAddresses: ['recipient@example.com'],
  bodyText: '본문 내용',
  attachmentIds: []
})

// 메일 상세 조회
const message = await api.mail.getMessage('message-id')

// 읽음 표시
await api.mail.markAsRead('message-id')
```

### 3. 첨부파일 API
```typescript
import api from '@/services/api'

// 파일 업로드
const attachment = await api.attachment.uploadAttachment(file, 'message-id')

// 파일 다운로드
await api.attachment.downloadFile('attachment-id', 'filename.pdf')

// 메타데이터 조회
const metadata = await api.attachment.getMetadata('attachment-id')
```

### 4. 에러 처리
```typescript
import api from '@/services/api'
import toast from 'react-hot-toast'

try {
  const result = await api.mail.sendMessage(messageData)
  toast.success('메일이 성공적으로 전송되었습니다.')
} catch (error) {
  // 자동 한글 에러 메시지
  const errorMessage = api.helper.handleError(error)
  toast.error(errorMessage)
}
```

## 🔄 마이그레이션 가이드

### 기존 코드에서 새로운 API로 전환

#### 1. Import 변경
```typescript
// ❌ 이전 (삭제됨)
import { typedApi } from '@/services/typedApiClient'
import { authApi, mailApi } from '@/services/api'

// ✅ 현재
import api from '@/services/api'
```

#### 2. API 호출 변경
```typescript
// ❌ 이전
const messages = await typedApi.mail.getMessages()
const user = await authApi.getMe()

// ✅ 현재
const messages = await api.mail.getMessages()
const user = await api.auth.getMe()
```

#### 3. 타입 Import
```typescript
// ✅ 자동 생성된 타입 사용
import type { 
  MessageDto, 
  UserDto, 
  AttachmentDto 
} from '@/types/generated/models'

import type {
  PageResponse,
  ApiResponse
} from '@/types/generated/common'
```

## 🔧 설정 파일 설명

### services/apiClient.ts
- **역할**: Axios 인스턴스 생성 및 설정
- **기능**:
  - Request/Response 인터셉터
  - 자동 토큰 추가
  - 401 에러 시 토큰 갱신
  - 전역 에러 처리

### services/api/index.ts
- **역할**: 통합 API 서비스 제공
- **기능**:
  - 모든 API 메서드 중앙 관리
  - 타입 안전성 보장
  - 도메인별 서비스 그룹화

### openapi.config.js
- **역할**: OpenAPI 타입 생성 설정
- **설정**:
  - 백엔드 API URL
  - 생성 옵션 및 형식
  - TypeScript 컴파일러 호환성

## 💡 팁 & 베스트 프랙티스

### 1. 개발 중 자동 갱신
```bash
# 백엔드 API 변경 시마다 실행
pnpm run dev:generate

# watch 모드로 실행 (선택사항)
nodemon --watch ../backend/src --exec "pnpm run dev:generate"
```

### 2. 스토어에서 사용
```typescript
import { create } from 'zustand'
import api from '@/services/api'
import type { MessageDto, PageResponse } from '@/types/generated'

interface MailStore {
  messages: PageResponse<MessageDto> | null
  fetchMessages: () => Promise<void>
}

const useMailStore = create<MailStore>((set) => ({
  messages: null,
  fetchMessages: async () => {
    const messages = await api.mail.getMessages()
    set({ messages })
  }
}))
```

### 3. React Query와 함께 사용
```typescript
import { useQuery } from '@tanstack/react-query'
import api from '@/services/api'

function useMessages(mailboxId: string) {
  return useQuery({
    queryKey: ['messages', mailboxId],
    queryFn: () => api.mail.getMessages({ mailboxId })
  })
}
```

## 🐛 문제 해결

### 일반적인 문제들

1. **타입 import 오류**
   ```bash
   # TypeScript 서버 재시작
   Ctrl+Shift+P → "TypeScript: Restart TS Server"
   ```

2. **API 호출 실패**
   ```typescript
   // apiClient의 인터셉터가 자동으로 처리
   // 토큰 만료 → 자동 갱신
   // 500 에러 → Toast 알림
   ```

3. **타입 불일치**
   ```bash
   # OpenAPI 스펙 재생성
   pnpm run dev:generate
   ```

### 환경별 설정
```bash
# .env.development
VITE_API_BASE_URL=http://localhost:3001

# .env.production  
VITE_API_BASE_URL=https://api.workith.com
```

## ✨ 주요 혜택

1. **완전한 타입 안전성**: 컴파일 타임 에러 검증
2. **자동 완성**: IDE에서 모든 API 메서드와 파라미터 자동 완성
3. **중앙 집중 관리**: 모든 API 로직이 한 곳에
4. **자동 에러 처리**: 인터셉터를 통한 일관된 에러 처리
5. **토큰 자동 관리**: 401 에러 시 자동 토큰 갱신
6. **한글 에러 메시지**: 사용자 친화적인 에러 메시지

## 📚 관련 문서

- API 서비스 구현: `/src/services/api/`
- Axios 클라이언트 설정: `/src/services/apiClient.ts`
- 타입 정의: `/src/types/generated/`
- 백엔드 API 문서: http://localhost:8082/swagger-ui.html

OpenAPI 기반 타입 안전 API 시스템이 완전히 구성되었습니다! 🎉