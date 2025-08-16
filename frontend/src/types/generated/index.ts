/**
 * Workith Mail API 타입 정의 진입점
 * 
 * 이 파일은 OpenAPI 스펙에서 자동 생성된 모든 타입과 API 클라이언트를 내보냅니다.
 * 다른 모듈에서 API 관련 타입을 import할 때 이 파일을 통해 접근하세요.
 * 
 * 예시:
 * ```typescript
 * import { MessageDto, UserDto, mailApi } from '@/types/generated'
 * ```
 * 
 * @generated 이 파일의 내용은 자동 생성됩니다. 수동 편집 금지.
 */

// Schema 타입 정의 (openapi-typescript로 생성)
export * from './schema'

// API 서비스 클라이언트 (openapi-typescript-codegen으로 생성)
export * from './services'

// 모델 타입 정의
export * from './models'

// 공통 API 응답 타입
export * from './common'

/**
 * 재사용 가능한 타입 별칭들
 * 자주 사용되는 복잡한 타입에 대한 단축 별칭을 제공합니다.
 */

// 페이지네이션 관련 타입
export type PaginatedResponse<T> = {
  content: T[]
  totalElements: number
  totalPages: number
  size: number
  number: number
  first: boolean
  last: boolean
  empty: boolean
}

// API 응답 래퍼 타입
export type ApiResponse<T> = {
  success: boolean
  data: T
  message?: string
  timestamp: string
}

// 에러 응답 타입
export type ErrorResponse = {
  success: false
  error: string
  message: string
  timestamp: string
  path?: string
}

/**
 * 공통 엔티티 기본 타입
 * 모든 엔티티가 공통으로 가지는 필드들
 */
export type BaseEntity = {
  id: string
  createdAt: string
  updatedAt: string
}

/**
 * API 요청 옵션 타입
 * 모든 API 호출에 공통으로 사용되는 옵션들
 */
export type ApiRequestOptions = {
  signal?: AbortSignal
  timeout?: number
  headers?: Record<string, string>
}