import { useTranslation as useI18nTranslation } from 'react-i18next'

// 네임스페이스별 타입 정의
type Namespace = 'common' | 'auth' | 'mail' | 'filters' | 'templates' | 'dashboard' | 'signatures' | 'connection' | 'user' | 'notifications' | 'compose' | 'messageDetail' | 'ui'

// 네임스페이스별 번역 함수 타입
type TranslationFunction = {
  t: (key: string, options?: any) => string
  i18n: any
  ready: boolean
}

/**
 * 네임스페이스별 번역 훅
 * @param namespace 번역 파일 네임스페이스
 * @returns 번역 함수와 관련 상태
 */
export function useTranslation(namespace: Namespace): TranslationFunction {
  const { t, i18n, ready } = useI18nTranslation(namespace)
  
  return {
    t,
    i18n,
    ready
  }
}

/**
 * 공통 번역 훅 (기본값)
 * @returns 공통 번역 함수와 관련 상태
 */
export function useCommonTranslation(): TranslationFunction {
  return useTranslation('common')
}

/**
 * 인증 관련 번역 훅
 * @returns 인증 번역 함수와 관련 상태
 */
export function useAuthTranslation(): TranslationFunction {
  return useTranslation('auth')
}

/**
 * 메일 관련 번역 훅
 * @returns 메일 번역 함수와 관련 상태
 */
export function useMailTranslation(): TranslationFunction {
  return useTranslation('mail')
}

/**
 * 필터 관련 번역 훅
 * @returns 필터 번역 함수와 관련 상태
 */
export function useFiltersTranslation(): TranslationFunction {
  return useTranslation('filters')
}

/**
 * 템플릿 관련 번역 훅
 * @returns 템플릿 번역 함수와 관련 상태
 */
export function useTemplatesTranslation(): TranslationFunction {
  return useTranslation('templates')
}

/**
 * 대시보드 관련 번역 훅
 * @returns 대시보드 번역 함수와 관련 상태
 */
export function useDashboardTranslation(): TranslationFunction {
  return useTranslation('dashboard')
}

/**
 * 서명 관련 번역 훅
 * @returns 서명 번역 함수와 관련 상태
 */
export function useSignaturesTranslation(): TranslationFunction {
  return useTranslation('signatures')
}

/**
 * 연결 상태 관련 번역 훅
 * @returns 연결 상태 번역 함수와 관련 상태
 */
export function useConnectionTranslation(): TranslationFunction {
  return useTranslation('connection')
}

/**
 * 사용자 관련 번역 훅
 * @returns 사용자 번역 함수와 관련 상태
 */
export function useUserTranslation(): TranslationFunction {
  return useTranslation('user')
}

/**
 * 알림 관련 번역 훅
 * @returns 알림 번역 함수와 관련 상태
 */
export function useNotificationsTranslation(): TranslationFunction {
  return useTranslation('notifications')
}

/**
 * 메일 작성 관련 번역 훅
 * @returns 메일 작성 번역 함수와 관련 상태
 */
export function useComposeTranslation(): TranslationFunction {
  return useTranslation('compose')
}

/**
 * 메시지 상세 관련 번역 훅
 * @returns 메시지 상세 번역 함수와 관련 상태
 */
export function useMessageDetailTranslation(): TranslationFunction {
  return useTranslation('messageDetail')
}

/**
 * UI 컴포넌트 관련 번역 훅
 * @returns UI 컴포넌트 번역 함수와 관련 상태
 */
export function useUiTranslation(): TranslationFunction {
  return useTranslation('ui')
}
