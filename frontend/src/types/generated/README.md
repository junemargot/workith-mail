# OpenAPI TypeScript 타입 자동 생성 가이드

이 문서는 Workith Mail 프론트엔드에서 OpenAPI 스펙을 기반으로 TypeScript 타입을 자동 생성하고 사용하는 방법을 설명합니다.

## 📋 목차

1. [개요](#개요)
2. [설치된 패키지](#설치된-패키지)
3. [사용 가능한 스크립트](#사용-가능한-스크립트)
4. [타입 생성 방법](#타입-생성-방법)
5. [생성된 파일 구조](#생성된-파일-구조)
6. [사용법 예시](#사용법-예시)
7. [주의사항](#주의사항)
8. [트러블슈팅](#트러블슈팅)

## 🎯 개요

이 프로젝트는 백엔드의 OpenAPI 스펙(Swagger)에서 자동으로 TypeScript 타입과 API 클라이언트를 생성하여 타입 안전성을 보장합니다.

### 주요 기능
- ✅ OpenAPI 스펙에서 TypeScript 타입 자동 생성
- ✅ Axios 기반 API 클라이언트 자동 생성
- ✅ 기존 인증 로직과 완벽 통합
- ✅ 한글 주석 및 에러 메시지 지원
- ✅ 타입 안전한 API 호출 보장

## 📦 설치된 패키지

```json
{
  "openapi-typescript": "^7.9.1",
  "openapi-typescript-codegen": "^0.29.0"
}
```

- **openapi-typescript**: 순수 TypeScript 타입 정의 생성
- **openapi-typescript-codegen**: API 클라이언트 코드 생성

## 🚀 사용 가능한 스크립트

### 1. 기본 타입 생성 (백엔드 실행 필요)
```bash
# 백엔드가 localhost:8082에서 실행 중일 때
pnpm run generate:types    # 타입만 생성
pnpm run generate:client   # API 클라이언트만 생성
pnpm run generate:api      # 타입 + 클라이언트 모두 생성
```

### 2. 파일 기반 타입 생성 (권장)
```bash
# OpenAPI 스펙 파일 다운로드 + 타입 생성
pnpm run dev:generate

# 또는 단계별로
pnpm run update:openapi     # openapi.json 파일 다운로드
pnpm run generate:api:file  # 다운로드된 파일에서 타입 생성
```

## 📂 생성된 파일 구조

```
src/types/generated/
├── index.ts              # 진입점 (수동 관리)
├── common.ts             # 공통 타입 정의 (수동 관리)
├── schema.ts             # OpenAPI 스펙 타입 (자동 생성)
├── services/             # API 서비스 클라이언트 (자동 생성)
│   ├── index.ts
│   ├── AuthService.ts
│   ├── MailService.ts
│   └── ...
├── models/               # 데이터 모델 (자동 생성)
│   ├── index.ts
│   ├── MessageDto.ts
│   ├── UserDto.ts
│   └── ...
└── core/                 # 클라이언트 코어 (자동 생성)
    ├── ApiClient.ts
    ├── request.ts
    └── ...
```

## 🔄 타입 생성 방법

### 방법 1: 직접 API 호출 (백엔드 실행 필요)

1. 백엔드 서버 실행
```bash
cd ../backend
./gradlew bootRun
```

2. 타입 생성
```bash
cd frontend
pnpm run generate:api
```

### 방법 2: 파일 기반 생성 (권장)

1. 한 번에 실행
```bash
pnpm run dev:generate
```

2. 또는 단계별 실행
```bash
# 1. OpenAPI 스펙 다운로드
pnpm run update:openapi

# 2. 타입 생성
pnpm run generate:api:file
```

## 💻 사용법 예시

### 기본 사용법

```typescript
import { typedApi, MessageDto, UserDto } from '@/types/generated'

// 타입 안전한 API 호출
const messages: PageResponse<MessageDto> = await typedApi.mail.getMessages({
  page: 0,
  size: 20,
  sortBy: 'sentAt',
  sortDir: 'desc'
})

// 사용자 정보 조회
const user: UserDto = await typedApi.auth.getMe()

// 메시지 전송
const sentMessage: MessageDto = await typedApi.mail.sendMessage({
  subject: '테스트 메일',
  to: ['test@example.com'],
  body: '안녕하세요!'
})
```

### 에러 처리

```typescript
import { typedApi } from '@/types/generated'
import toast from 'react-hot-toast'

try {
  const messages = await typedApi.mail.getMessages()
  // 성공 처리
} catch (error) {
  // 한글 에러 메시지 표시
  const errorMessage = typedApi.helper.handleError(error)
  toast.error(errorMessage)
}
```

### React 컴포넌트에서 사용

```typescript
import React, { useEffect, useState } from 'react'
import { MessageDto, PageResponse, typedApi } from '@/types/generated'

export const MessageList: React.FC = () => {
  const [messages, setMessages] = useState<PageResponse<MessageDto> | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    const fetchMessages = async () => {
      try {
        setLoading(true)
        const result = await typedApi.mail.getMessages({
          page: 0,
          size: 20
        })
        setMessages(result)
      } catch (err) {
        setError(typedApi.helper.handleError(err))
      } finally {
        setLoading(false)
      }
    }

    fetchMessages()
  }, [])

  if (loading) return <div>로딩 중...</div>
  if (error) return <div>에러: {error}</div>
  if (!messages) return <div>메시지가 없습니다.</div>

  return (
    <div>
      {messages.content.map((message: MessageDto) => (
        <div key={message.id}>
          <h3>{message.subject}</h3>
          <p>보낸이: {message.fromAddress}</p>
          <p>받은 시간: {new Date(message.sentAt).toLocaleString()}</p>
        </div>
      ))}
    </div>
  )
}
```

### Zustand 스토어에서 사용

```typescript
import { create } from 'zustand'
import { MessageDto, PageResponse, typedApi } from '@/types/generated'

interface MailState {
  messages: PageResponse<MessageDto> | null
  loading: boolean
  error: string | null
  fetchMessages: (params?: { page?: number; size?: number }) => Promise<void>
  sendMessage: (messageData: any) => Promise<void>
}

export const useMailStore = create<MailState>((set, get) => ({
  messages: null,
  loading: false,
  error: null,

  fetchMessages: async (params = {}) => {
    set({ loading: true, error: null })
    try {
      const messages = await typedApi.mail.getMessages({
        page: 0,
        size: 20,
        ...params
      })
      set({ messages, loading: false })
    } catch (error) {
      const errorMessage = typedApi.helper.handleError(error)
      set({ error: errorMessage, loading: false })
    }
  },

  sendMessage: async (messageData) => {
    set({ loading: true, error: null })
    try {
      await typedApi.mail.sendMessage(messageData)
      // 메시지 목록 새로고침
      await get().fetchMessages()
    } catch (error) {
      const errorMessage = typedApi.helper.handleError(error)
      set({ error: errorMessage, loading: false })
    }
  }
}))
```

## ⚠️ 주의사항

### 자동 생성 파일 수정 금지
- `schema.ts`, `services/`, `models/`, `core/` 디렉토리의 파일들은 자동 생성되므로 직접 편집하지 마세요.
- 수정이 필요한 경우 백엔드 API 스펙을 변경하고 타입을 재생성하세요.

### Git 관리
- 자동 생성된 파일들은 `.gitignore`에 포함되어 있습니다.
- `index.ts`와 `common.ts`는 수동 관리되므로 Git에 포함됩니다.

### 백엔드 의존성
- 타입 생성은 백엔드 서버가 실행되어야 하거나, 최신 OpenAPI 스펙 파일이 필요합니다.
- 백엔드 API가 변경되면 타입을 재생성해야 합니다.

### 개발 워크플로우
1. 백엔드 API 개발/수정
2. 백엔드 서버 실행 또는 OpenAPI 스펙 파일 업데이트
3. `pnpm run dev:generate` 실행
4. 프론트엔드에서 새로운 타입 사용

## 🔧 트러블슈팅

### 1. 백엔드 연결 오류
```bash
# 에러: Could not connect to http://localhost:8082/api-docs
```
**해결법:**
- 백엔드 서버가 실행 중인지 확인
- 포트 번호가 올바른지 확인 (8082)
- 파일 기반 생성 사용: `pnpm run dev:generate`

### 2. 타입 생성 실패
```bash
# 에러: Unable to parse OpenAPI spec
```
**해결법:**
- OpenAPI 스펙의 유효성 확인
- 백엔드 Swagger UI에서 스펙 확인: `http://localhost:8082/swagger-ui.html`
- 캐시 정리 후 재시도

### 3. 타입 import 오류
```typescript
// 에러: Cannot find module '@/types/generated'
```
**해결법:**
- 타입이 생성되었는지 확인: `ls src/types/generated/`
- TypeScript 서버 재시작: VS Code에서 `Ctrl+Shift+P` → "TypeScript: Restart TS Server"
- 프로젝트 재빌드: `pnpm run build`

### 4. 환경별 URL 설정
개발/프로덕션 환경에 따라 API URL을 다르게 설정하려면:

```bash
# .env.development
VITE_API_BASE_URL=http://localhost:8082

# .env.production
VITE_API_BASE_URL=https://api.workith.com
```

### 5. 캐시 문제
타입이 업데이트되지 않는 경우:
```bash
# 생성된 파일 삭제
rm -rf src/types/generated/schema.ts src/types/generated/services/ src/types/generated/models/ src/types/generated/core/

# 타입 재생성
pnpm run dev:generate
```

## 📚 추가 리소스

- [OpenAPI TypeScript 공식 문서](https://github.com/drwpow/openapi-typescript)
- [OpenAPI TypeScript Codegen 공식 문서](https://github.com/ferdikoomen/openapi-typescript-codegen)
- [백엔드 Swagger UI](http://localhost:8082/swagger-ui.html)
- [프로젝트 API 문서](/docs/03_guides/03_api_reference/rest_api_documentation.md)

## 🤝 기여하기

타입 생성 관련 개선사항이나 버그가 있다면 이슈를 등록해주세요.

1. 문제 상황 설명
2. 재현 단계
3. 예상 결과 vs 실제 결과
4. 환경 정보 (Node.js 버전, 패키지 버전 등)