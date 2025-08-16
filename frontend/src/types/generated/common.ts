/**
 * 공통 API 타입 정의
 * 
 * 이 파일은 모든 API에서 공통으로 사용되는 타입들을 정의합니다.
 * OpenAPI 스펙에서 자동 생성되지 않는 공통 패턴들을 포함합니다.
 * 
 * @generated 부분적으로 자동 생성되며, 공통 타입은 수동으로 관리됩니다.
 */

/**
 * 페이지네이션 요청 파라미터
 * Spring Data의 Pageable 인터페이스와 호환됩니다.
 */
export interface PageRequest {
  /** 페이지 번호 (0부터 시작) */
  page?: number
  /** 페이지 크기 (기본값: 20) */
  size?: number
  /** 정렬 기준 필드명 */
  sortBy?: string
  /** 정렬 방향 (asc, desc) */
  sortDir?: 'asc' | 'desc'
}

/**
 * 페이지네이션 응답 타입
 * Spring Data의 Page 인터페이스와 호환됩니다.
 */
export interface PageResponse<T> {
  /** 현재 페이지의 데이터 배열 */
  content: T[]
  /** 전체 요소 수 */
  totalElements: number
  /** 전체 페이지 수 */
  totalPages: number
  /** 현재 페이지 크기 */
  size: number
  /** 현재 페이지 번호 (0부터 시작) */
  number: number
  /** 첫 번째 페이지 여부 */
  first: boolean
  /** 마지막 페이지 여부 */
  last: boolean
  /** 빈 페이지 여부 */
  empty: boolean
}

/**
 * 공통 API 응답 래퍼
 * 모든 성공 응답에 사용되는 표준 형식입니다.
 */
export interface ApiSuccessResponse<T = any> {
  /** 요청 성공 여부 */
  success: true
  /** 응답 데이터 */
  data: T
  /** 추가 메시지 (선택사항) */
  message?: string
  /** 응답 생성 시각 */
  timestamp: string
}

/**
 * 공통 API 에러 응답
 * 모든 에러 응답에 사용되는 표준 형식입니다.
 */
export interface ApiErrorResponse {
  /** 요청 성공 여부 */
  success: false
  /** 에러 코드 */
  error: string
  /** 에러 메시지 */
  message: string
  /** 응답 생성 시각 */
  timestamp: string
  /** 요청 경로 (선택사항) */
  path?: string
  /** 상세 에러 정보 (개발 환경에서만 포함) */
  details?: Record<string, any>
}

/**
 * 통합 API 응답 타입
 * 성공과 에러 응답을 모두 포함하는 유니온 타입입니다.
 */
export type ApiResponse<T = any> = ApiSuccessResponse<T> | ApiErrorResponse

/**
 * 검색 요청 파라미터
 * 공통 검색 기능에서 사용되는 파라미터들입니다.
 */
export interface SearchRequest extends PageRequest {
  /** 검색 키워드 */
  keyword?: string
  /** 검색 필터 */
  filters?: Record<string, any>
  /** 검색 범위 */
  scope?: string[]
}

/**
 * 파일 업로드 관련 공통 타입
 */
export interface FileUploadResponse {
  /** 업로드된 파일 ID */
  fileId: string
  /** 원본 파일명 */
  originalName: string
  /** 파일 크기 (바이트) */
  size: number
  /** MIME 타입 */
  contentType: string
  /** 업로드 완료 시각 */
  uploadedAt: string
  /** 다운로드 URL (임시) */
  downloadUrl?: string
}

/**
 * 멀티파트 업로드 관련 타입
 */
export interface MultipartUploadInitResponse {
  /** 업로드 ID */
  uploadId: string
  /** 파일 ID */
  fileId: string
  /** 프리사인드 URL 목록 */
  presignedUrls: string[]
}

/**
 * 업로드 진행 상태 타입
 */
export interface UploadProgress {
  /** 업로드된 바이트 수 */
  loaded: number
  /** 전체 파일 크기 */
  total: number
  /** 진행률 (0-100) */
  percentage: number
  /** 업로드 속도 (bytes/sec) */
  speed?: number
  /** 예상 남은 시간 (초) */
  timeRemaining?: number
}

/**
 * WebSocket 메시지 타입
 */
export interface WebSocketMessage<T = any> {
  /** 메시지 타입 */
  type: string
  /** 메시지 데이터 */
  data: T
  /** 메시지 ID */
  messageId: string
  /** 전송 시각 */
  timestamp: string
  /** 발신자 ID */
  senderId?: string
}

/**
 * 인증 토큰 정보
 */
export interface TokenInfo {
  /** JWT 액세스 토큰 */
  accessToken: string
  /** 리프레시 토큰 */
  refreshToken: string
  /** 토큰 타입 (Bearer) */
  tokenType: string
  /** 만료 시간 (초) */
  expiresIn: number
  /** 발급 시각 */
  issuedAt: string
}

/**
 * 정렬 옵션 타입
 */
export interface SortOption {
  /** 정렬 필드명 */
  field: string
  /** 정렬 방향 */
  direction: 'asc' | 'desc'
  /** 정렬 우선순위 */
  priority?: number
}