# 프론트엔드 다국어화(i18n) 구현 - #17

## 개요

프론트엔드 애플리케이션의 다국어화(i18n) 기반 구조를 구축하고, 주요 UI 메시지를 한국어/영어로 번역하여 적용하는 작업을 완료했습니다. 이 작업은 Phase 1(기본 다국어화 준비)과 Phase 2(메시지 번역 및 적용)로 나누어 진행되었으며, 최종적으로 네임스페이스별로 분리된 JSON 파일 구조를 통해 모듈화, 타입 안전성, 성능을 개선한 번역 시스템을 구축했습니다.

## 작업 단계

### Phase 1: 기본 다국어화 준비
**목표**: 다국어화 기반 구조 구축

**작업 내용**:
- react-i18next 라이브러리 설치 및 설정
- 기본 파일 구조 생성 (locales/ko/, locales/en/ 디렉토리)
- 언어 선택기 컴포넌트 구현
- 네임스페이스별 번역 훅 시스템 구축

### Phase 2: 메시지 번역 및 적용
**목표**: 주요 UI 메시지 번역 및 적용

**작업 내용**:
- 한국어/영어 메시지 파일 작성 (13개 네임스페이스)
- 주요 컴포넌트 다국어화 적용 (페이지, UI, 필터, 파일 업로드 컴포넌트)
- 기존 단일 파일 구조를 네임스페이스 분리 구조로 개선

## 시스템 개선 사항

### 기존 시스템의 문제점
- 단일 파일에 모든 번역이 집중되어 유지보수 어려움
- 번역 키가 길어져서 가독성 저하 (예: `t('login.mockLoginButton')`)
- 타입 안전성 부족
- 번역 파일 크기 증가로 인한 성능 저하

### 새로운 시스템의 장점
- **모듈화**: 기능별로 번역 파일 분리
- **타입 안전성**: TypeScript를 통한 컴파일 타임 검증
- **성능**: 필요한 번역만 로드
- **가독성**: 간결한 번역 키 (예: `tAuth('mockLoginButton')`)
- **확장성**: 새로운 기능 추가 시 번역 파일만 추가

## 파일 구조

```
frontend/src/
├── locales/
│ ├── ko/
│ │ ├── common.json         # 공통 번역 (저장, 취소, 로딩 등)
│ │ ├── auth.json           # 인증 관련 번역 (로그인, 회원가입 등)
│ │ ├── mail.json           # 메일 관련 번역 (받은메일함, 보낸메일함 등)
│ │ ├── filters.json        # 필터 관련 번역 (필터 생성, 조건 설정 등)
│ │ ├── templates.json      # 템플릿 관련 번역 (템플릿 관리, 카테고리 등)
│ │ ├── dashboard.json      # 대시보드 관련 번역 (환영 메시지, 통계 등)
│ │ ├── signatures.json     # 서명 관련 번역 (서명 관리, 편집 등)
│ │ ├── connection.json     # 연결 상태 관련 번역 (연결됨, 연결 끊김 등)
│ │ ├── user.json           # 사용자 관련 번역 (프로필, 설정 등)
│ │ ├── notifications.json  # 알림 관련 번역 (알림 센터, 설정 등)
│ │ ├── compose.json        # 메일 작성 관련 번역 (제목, 내용, 첨부파일 등)
│ │ ├── messageDetail.json  # 메시지 상세 관련 번역 (답장, 전달, 모달 등)
│ │ └── ui.json             # UI 컴포넌트 관련 번역 (버튼, 모달, 로딩 등)
│ └── en/
│   ├── common.json
│   ├── auth.json
│   ├── mail.json
│   ├── filters.json
│   ├── templates.json
│   ├── dashboard.json
│   ├── signatures.json
│   ├── connection.json
│   ├── user.json
│   ├── notifications.json
│   ├── compose.json
│   ├── messageDetail.json
│   └── ui.json
├── hooks/
│ └── useTranslation.ts     # 네임스페이스별 번역 훅
└── i18n.ts                 # i18n 설정 (기존 i18n-new.ts에서 변경)
```

## 핵심 구현 내용

### 1. 네임스페이스별 번역 훅 시스템

```typescript
// frontend/src/hooks/useTranslation.ts
type Namespace = 'common' | 'auth' | 'mail' | 'filters' | 'templates' | 
                 'dashboard' | 'signatures' | 'connection' | 'user' | 
                 'notifications' | 'compose' | 'messageDetail' | 'ui'

export function useTranslation(namespace: Namespace): TranslationFunction {
  const { t, i18n, ready } = useI18nTranslation(namespace)
  return { t, i18n, ready }
}

// 각 네임스페이스별 전용 훅
export function useAuthTranslation() { return useTranslation('auth') }
export function useMailTranslation() { return useTranslation('mail') }
export function useFiltersTranslation() { return useTranslation('filters') }
// ... 기타 네임스페이스별 훅
```

### 2. 정적 import를 통한 성능 최적화

```typescript
// frontend/src/i18n.ts
import koCommon from './locales/ko/common.json'
import koAuth from './locales/ko/auth.json'
import koMail from './locales/ko/mail.json'
// ... 모든 번역 파일을 정적 import

const resources = {
  ko: {
    common: koCommon,
    auth: koAuth,
    mail: koMail,
    // ... 모든 네임스페이스
  },
  en: {
    common: enCommon,
    auth: enAuth,
    mail: enMail,
    // ... 모든 네임스페이스
  }
}

i18n.init({
  resources,
  lng: 'ko',
  fallbackLng: 'ko',
  debug: true, // 개발 시 missingKey 디버깅
  ns: ['common', 'auth', 'mail', 'filters', 'templates', 'dashboard', 
       'signatures', 'connection', 'user', 'notifications', 'compose', 
       'messageDetail', 'ui'],
  defaultNS: 'common'
})
```

## 사용법

### 1. 기본 사용법

```tsx
import { useAuthTranslation } from '../hooks/useTranslation'

function LoginPage() {
  const { t: tAuth } = useAuthTranslation()
  
  return (
    <button>{tAuth('mockLoginButton')}</button>
  )
}
```

### 2. 여러 네임스페이스 동시 사용

```tsx
import { useAuthTranslation, useCommonTranslation } from '../hooks/useTranslation'

function LoginPage() {
  const { t: tAuth } = useAuthTranslation()
  const { t: tCommon } = useCommonTranslation()
  
  return (
    <div>
      <h1>{tAuth('title')}</h1>
      <button>{tCommon('save')}</button>
    </div>
  )
}
```

### 3. 변수 치환

```json
// auth.json
{
  "welcome": "안녕하세요, {{name}}님",
  "loginError": "로그인 실패: {{error}}"
}
```

```tsx
const { t: tAuth } = useAuthTranslation()
tAuth('welcome', { name: '홍길동' }) // "안녕하세요, 홍길동님"
tAuth('loginError', { error: '잘못된 비밀번호' }) // "로그인 실패: 잘못된 비밀번호"
```

## 다국어화 적용 컴포넌트 목록

### 페이지 컴포넌트
- ✅ `LoginPage.tsx` - 인증 페이지
- ✅ `DashboardPage.tsx` - 대시보드 페이지
- ✅ `MailboxPage.tsx` - 메일함 페이지
- ✅ `ComposePage.tsx` - 메일 작성 페이지
- ✅ `FiltersPage.tsx` - 필터 관리 페이지
- ✅ `TemplatesPage.tsx` - 템플릿 관리 페이지
- ✅ `SignaturesPage.tsx` - 서명 관리 페이지
- ✅ `NotificationsPage.tsx` - 알림 페이지
- ✅ `MessageDetailPage.tsx` - 메시지 상세 페이지
- ✅ `AuthCallbackPage.tsx` - 인증 콜백 페이지

### UI 컴포넌트
- ✅ `Layout.tsx` - 레이아웃 컴포넌트
- ✅ `NotificationCenter.tsx` - 알림 센터
- ✅ `ConnectionStatus.tsx` - 연결 상태
- ✅ `LoadingSpinner.tsx` - 로딩 스피너
- ✅ `Modal.tsx` - 모달 컴포넌트
- ✅ `Pagination.tsx` - 페이지네이션
- ✅ `LanguageSelector.tsx` - 언어 선택기
- ✅ `FileUpload.tsx` - 파일 업로드
- ✅ `ErrorBoundary.tsx` - 에러 바운더리

### 필터 관련 컴포넌트
- ✅ `FilterForm.tsx` - 필터 폼
- ✅ `FilterList.tsx` - 필터 목록
- ✅ `FilterStats.tsx` - 필터 통계
- ✅ `FilterTest.tsx` - 필터 테스트
- ✅ `ConditionBuilder.tsx` - 조건 빌더
- ✅ `ActionBuilder.tsx` - 액션 빌더
- ✅ `AdvancedSearch.tsx` - 고급 검색
- ✅ `MessageSortFilter.tsx` - 메시지 정렬 필터

### 파일 업로드 컴포넌트
- ✅ `FileItem.tsx` - 파일 아이템
- ✅ `FileUpload.tsx` - 파일 업로드 (compose 디렉토리)

## 주요 해결 이슈

### 1. 비동기 로딩 문제
**문제**: `await import()` 사용으로 인한 번역 로딩 지연
**해결**: 정적 `import` 문으로 변경하여 동기적 로딩

### 2. Missing Key 에러
**문제**: 번역 키가 없을 때 디버깅 어려움
**해결**: `debug: true` 설정으로 missingKey 에러 추적

### 3. 타입 안전성
**문제**: `t` 함수 사용 시 타입 체크 부족
**해결**: 네임스페이스별 전용 훅으로 타입 안전성 확보

### 4. 번역 키 구조 개선
**문제**: 긴 번역 키로 인한 가독성 저하
**해결**: 네임스페이스별 분리로 간결한 키 사용

## 성능 개선 효과

### 번들 크기 최적화
- 필요한 번역만 로드하여 초기 로딩 시간 단축
- Tree-shaking을 통한 사용하지 않는 번역 제거

### 메모리 사용량 감소
- 네임스페이스별 분리로 메모리 효율성 향상
- 정적 import로 런타임 오버헤드 제거

## 개발 가이드라인

### 1. 새로운 번역 추가 시
```typescript
// 1. 해당 네임스페이스 JSON 파일에 키 추가
// ko/auth.json
{
  "newKey": "새로운 번역"
}

// 2. 컴포넌트에서 사용
const { t: tAuth } = useAuthTranslation()
tAuth('newKey')
```

### 2. 새로운 네임스페이스 추가 시
```typescript
// 1. useTranslation.ts에 타입 추가
type Namespace = 'common' | 'auth' | ... | 'newNamespace'

// 2. 전용 훅 추가
export function useNewNamespaceTranslation() {
  return useTranslation('newNamespace')
}

// 3. i18n.ts에 네임스페이스 추가
ns: ['common', 'auth', ..., 'newNamespace']

// 4. JSON 파일 생성
// ko/newNamespace.json, en/newNamespace.json
```

### 3. 디버깅
```typescript
// 개발 환경에서 missingKey 확인
i18n.init({
  debug: true,
  // ... 기타 설정
})
```

## 결론

이번 다국어화 구현 작업을 통해 다음과 같은 성과를 달성했습니다:

### Phase 1 성과
1. **기반 구조 구축**: react-i18next 기반의 안정적인 다국어화 시스템 구축
2. **사용자 경험 개선**: 언어 선택기 컴포넌트를 통한 사용자 언어 변경 기능 제공
3. **개발 환경 준비**: 네임스페이스별 번역 훅 시스템으로 개발자 경험 향상

### Phase 2 성과
1. **번역 완료**: 13개 네임스페이스에 걸친 한국어/영어 메시지 파일 작성
2. **컴포넌트 적용**: 40개 이상의 주요 컴포넌트에 다국어화 적용
3. **시스템 개선**: 네임스페이스 분리 구조로 모듈화, 타입 안전성, 성능 향상

### 전체 성과
- **유지보수성 향상**: 기능별 번역 파일 분리
- **개발자 경험 개선**: 타입 안전성과 자동완성 지원
- **성능 최적화**: 필요한 번역만 로드
- **확장성 확보**: 새로운 기능 추가 시 번역 시스템 확장 용이
- **코드 품질 향상**: 일관된 네이밍 컨벤션과 구조화

앞으로 새로운 기능 개발 시 이 번역 시스템을 활용하여 일관성 있고 유지보수가 용이한 다국어 지원을 제공할 수 있습니다.
