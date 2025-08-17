/**
 * 타입 안전성이 보장된 API 클라이언트
 *
 * 이 파일은 OpenAPI 스펙에서 자동 생성된 타입과 기존 Axios 기반 apiClient를 통합하여
 * 완전한 타입 안전성을 제공하는 API 클라이언트를 구현합니다.
 *
 * 주요 특징:
 * - OpenAPI 스펙 기반 타입 안전성
 * - 기존 인증 및 인터셉터 로직 유지
 * - 에러 처리 및 토큰 갱신 기능
 * - 한글 에러 메시지 지원
 */

import type { AxiosResponse } from 'axios'
import type {
  ApiResponse,
  PageRequest,
  PageResponse,
  TokenInfo,
} from '@/types/generated/common'
import { apiClient } from './api'

// 생성된 타입들을 import (백엔드가 실행되면 자동 생성됨)
// import type {
//   MessageDto,
//   UserDto,
//   MailboxDto,
//   AttachmentDto,
//   SendMessageRequest,
//   ReplyRequest,
//   ForwardRequest
// } from '@/types/generated'

/**
 * 임시 타입 정의 (백엔드 실행 후 생성된 타입으로 교체 예정)
 * TODO: 백엔드 OpenAPI 스펙에서 자동 생성된 타입으로 교체
 */
/**
 * 메시지 응답 DTO
 * 백엔드 MessageDto.Response와 완전히 일치
 */
export interface MessageDto {
  // 기본 식별자
  id: string
  messageId?: string // RFC 2822 Message-ID
  threadId?: string // 스레드 ID
  userId?: string // 사용자 ID
  mailboxId: string // 메일함 ID
  
  // 메시지 메타데이터
  subject: string
  fromAddress: string
  fromName?: string
  toAddresses: string[]
  ccAddresses?: string[]
  bccAddresses?: string[]
  replyTo?: string
  
  // 메시지 내용
  bodyText: string
  bodyHtml?: string
  
  // 우선순위 및 중요도
  priority?: number // 1-5 (1이 가장 높음)
  importance: 'LOW' | 'NORMAL' | 'HIGH'
  
  // 플래그 및 라벨
  flags?: string[]
  labels?: string[]
  
  // 크기 정보
  sizeBytes?: number
  
  // 첨부파일 정보
  hasAttachments?: boolean
  attachmentIds?: string[] // UUID 문자열 배열
  attachmentCount?: number
  attachments?: AttachmentDto[] // 첨부파일 상세 정보
  
  // 상태 정보
  isRead: boolean
  isStarred: boolean
  isSpam?: boolean
  
  // 날짜 정보
  sentAt?: string // ISO 8601 형식
  receivedAt?: string // ISO 8601 형식
  createdAt?: string // ISO 8601 형식
  updatedAt?: string // ISO 8601 형식
}

export interface UserDto {
  id: string
  email: string
  name: string
  profileImageUrl?: string
  role: 'ADMIN' | 'USER'
  status: 'ACTIVE' | 'INACTIVE'
  lastLoginAt?: string
  createdAt: string
  updatedAt: string
}

export interface MailboxDto {
  id: string
  name: string
  type: 'INBOX' | 'SENT' | 'DRAFTS' | 'TRASH' | 'CUSTOM'
  unreadCount: number
  messageCount: number // 백엔드와 일치하도록 수정
  userId: string
  parentId?: string
  sortOrder?: number
  createdAt?: string
  updatedAt?: string
  children?: MailboxDto[]
}

export interface AttachmentDto {
  id: string
  originalName: string
  filename: string
  contentType: string
  size: number
  bucketName: string
  objectName: string
  messageId?: string
  uploadedAt: string
}

/**
 * 메시지 발송 요청 DTO
 * 백엔드 MessageDto.Request와 일치
 */
export interface SendMessageRequest {
  subject: string
  toAddresses: string[] // 백엔드 필드명과 일치
  ccAddresses?: string[] // 백엔드 필드명과 일치
  bccAddresses?: string[] // 백엔드 필드명과 일치
  replyTo?: string
  bodyText: string // 백엔드 필드명과 일치
  bodyHtml?: string
  priority?: number // 기본값: 3
  importance?: 'LOW' | 'NORMAL' | 'HIGH' // 기본값: 'NORMAL'
  labels?: string[]
  attachmentIds?: string[] // UUID 문자열 배열로 전송
}

/**
 * 답장 요청 DTO
 * 백엔드 MessageDto.ReplyRequest와 일치
 */
export interface ReplyRequest {
  originalMessageId: string // UUID 문자열
  subject: string
  bodyText: string
  bodyHtml?: string
  priority?: number // 기본값: 3
  importance?: 'LOW' | 'NORMAL' | 'HIGH' // 기본값: 'NORMAL'
  labels?: string[]
  attachmentIds?: string[] // UUID 문자열 배열
}

/**
 * 전달 요청 DTO
 * 백엔드 MessageDto.ForwardRequest와 일치
 */
export interface ForwardRequest {
  originalMessageId: string // UUID 문자열
  toAddresses: string[] // 백엔드 필드명과 일치
  ccAddresses?: string[] // 백엔드 필드명과 일치
  bccAddresses?: string[] // 백엔드 필드명과 일치
  subject: string
  bodyText: string
  bodyHtml?: string
  priority?: number // 기본값: 3
  importance?: 'LOW' | 'NORMAL' | 'HIGH' // 기본값: 'NORMAL'
  labels?: string[]
  attachmentIds?: string[] // UUID 문자열 배열
}

/**
 * API 응답 헬퍼 함수들
 * 백엔드 응답 형식에 맞춰 타입 안전한 데이터 추출을 제공합니다.
 */
class ApiResponseHelper {
  /**
   * 성공 응답에서 데이터를 안전하게 추출합니다.
   * @param response Axios 응답 객체
   * @returns 타입이 보장된 데이터
   */
  static extractData<T>(response: AxiosResponse<ApiResponse<T>>): T {
    if (response.data.success) {
      return response.data.data
    }
    throw new Error(response.data.message || '알 수 없는 오류가 발생했습니다.')
  }

  /**
   * 페이지네이션 응답을 처리합니다.
   * @param response Axios 응답 객체
   * @returns 페이지네이션 데이터
   */
  static extractPageData<T>(
    response: AxiosResponse<ApiResponse<PageResponse<T>>>
  ): PageResponse<T> {
    return ApiResponseHelper.extractData(response)
  }

  /**
   * 에러 응답을 처리하고 한글 메시지를 반환합니다.
   * @param error API 에러
   * @returns 사용자 친화적인 에러 메시지
   */
  static handleError(error: any): string {
    if (error.response?.data?.message) {
      return error.response.data.message
    }

    const status = error.response?.status
    switch (status) {
      case 400:
        return '잘못된 요청입니다. 입력 내용을 확인해주세요.'
      case 401:
        return '인증이 필요합니다. 다시 로그인해주세요.'
      case 403:
        return '접근 권한이 없습니다.'
      case 404:
        return '요청한 리소스를 찾을 수 없습니다.'
      case 409:
        return '중복된 요청입니다.'
      case 422:
        return '입력 데이터가 올바르지 않습니다.'
      case 429:
        return '너무 많은 요청입니다. 잠시 후 다시 시도해주세요.'
      case 500:
        return '서버 내부 오류가 발생했습니다.'
      case 502:
        return '서버에 연결할 수 없습니다.'
      case 503:
        return '서비스를 사용할 수 없습니다.'
      default:
        return error.message || '알 수 없는 오류가 발생했습니다.'
    }
  }
}

/**
 * 타입 안전성이 보장된 인증 API
 */
export const typedAuthApi = {
  /**
   * Google OAuth2 로그인을 시작합니다.
   */
  initiateGoogleLogin: (): void => {
    window.location.href = 'http://localhost:8082/api/v1/oauth2/authorization/google'
  },

  /**
   * 개발용 목 로그인을 수행합니다.
   * @param loginData 로그인 정보
   * @returns 토큰 정보
   */
  mockLogin: async (loginData: { email: string; name: string }): Promise<TokenInfo> => {
    const response = await apiClient.post<ApiResponse<TokenInfo>>('/auth/mock-login', loginData)
    return ApiResponseHelper.extractData(response)
  },

  /**
   * 로그아웃을 수행합니다.
   */
  logout: async (): Promise<void> => {
    await apiClient.post('/auth/logout')
  },

  /**
   * 리프레시 토큰으로 새 액세스 토큰을 발급받습니다.
   * @param refreshToken 리프레시 토큰
   * @returns 새 토큰 정보
   */
  refreshToken: async (refreshToken: string): Promise<TokenInfo> => {
    const response = await apiClient.post<ApiResponse<TokenInfo>>('/auth/refresh', { refreshToken })
    return ApiResponseHelper.extractData(response)
  },

  /**
   * 현재 사용자 정보를 조회합니다.
   * @returns 사용자 정보
   */
  getMe: async (): Promise<UserDto> => {
    const response = await apiClient.get<ApiResponse<UserDto>>('/auth/me')
    return ApiResponseHelper.extractData(response)
  },
}

/**
 * 타입 안전성이 보장된 메일 API
 */
export const typedMailApi = {
  /**
   * 사용자의 메일박스 목록을 조회합니다.
   * @returns 메일박스 목록
   */
  getMailboxes: async (): Promise<MailboxDto[]> => {
    const response = await apiClient.get<ApiResponse<MailboxDto[]>>('/mailboxes')
    return ApiResponseHelper.extractData(response)
  },

  /**
   * 메시지 목록을 페이지네이션으로 조회합니다.
   * @param params 조회 조건
   * @returns 페이지네이션된 메시지 목록
   */
  getMessages: async (
    params?: PageRequest & {
      mailboxId?: string
      sortBy?: string
      sortDir?: string
    }
  ): Promise<PageResponse<MessageDto>> => {
    const response = await apiClient.get<ApiResponse<PageResponse<MessageDto>>>('/messages', {
      params,
    })
    return ApiResponseHelper.extractPageData(response)
  },

  /**
   * 특정 메시지의 상세 정보를 조회합니다.
   * @param messageId 메시지 ID
   * @returns 메시지 상세 정보
   */
  getMessage: async (messageId: string): Promise<MessageDto> => {
    const response = await apiClient.get<ApiResponse<MessageDto>>(`/messages/${messageId}`)
    return ApiResponseHelper.extractData(response)
  },

  /**
   * 새 메시지를 전송합니다.
   * @param message 전송할 메시지 정보
   * @returns 전송된 메시지 정보
   */
  sendMessage: async (message: SendMessageRequest): Promise<MessageDto> => {
    // 백엔드 MessageDto.Request 형식과 정확히 일치
    const response = await apiClient.post<ApiResponse<MessageDto>>('/messages', {
      subject: message.subject,
      toAddresses: message.toAddresses,
      ccAddresses: message.ccAddresses || [],
      bccAddresses: message.bccAddresses || [],
      replyTo: message.replyTo,
      bodyText: message.bodyText,
      bodyHtml: message.bodyHtml || message.bodyText,
      priority: message.priority || 3,
      importance: message.importance || 'NORMAL',
      labels: message.labels || [],
      attachmentIds: message.attachmentIds || [],
    })
    return ApiResponseHelper.extractData(response)
  },

  /**
   * 임시저장(초안)을 저장합니다.
   * @param message 저장할 메시지 정보
   * @returns 저장된 메시지 정보
   */
  saveDraft: async (message: SendMessageRequest): Promise<MessageDto> => {
    // 백엔드 MessageDto.Request 형식과 정확히 일치
    const response = await apiClient.post<ApiResponse<MessageDto>>('/messages/drafts', {
      subject: message.subject,
      toAddresses: message.toAddresses,
      ccAddresses: message.ccAddresses || [],
      bccAddresses: message.bccAddresses || [],
      replyTo: message.replyTo,
      bodyText: message.bodyText,
      bodyHtml: message.bodyHtml || message.bodyText,
      priority: message.priority || 3,
      importance: message.importance || 'NORMAL',
      labels: message.labels || [],
      attachmentIds: message.attachmentIds || [],
    })
    return ApiResponseHelper.extractData(response)
  },

  /**
   * 메시지에 답장합니다.
   * @param reply 답장 정보
   * @returns 답장 메시지 정보
   */
  replyToMessage: async (reply: ReplyRequest): Promise<MessageDto> => {
    const response = await apiClient.post<ApiResponse<MessageDto>>('/messages/reply', {
      originalMessageId: reply.originalMessageId,
      subject: reply.subject,
      bodyText: reply.bodyText,
      bodyHtml: reply.bodyHtml || reply.bodyText,
      priority: reply.priority || 3,
      importance: reply.importance || 'NORMAL',
    })
    return ApiResponseHelper.extractData(response)
  },

  /**
   * 메시지에 전체 답장합니다.
   * @param reply 답장 정보
   * @returns 답장 메시지 정보
   */
  replyAllToMessage: async (reply: ReplyRequest): Promise<MessageDto> => {
    const response = await apiClient.post<ApiResponse<MessageDto>>('/messages/reply-all', {
      originalMessageId: reply.originalMessageId,
      subject: reply.subject,
      bodyText: reply.bodyText,
      bodyHtml: reply.bodyHtml || reply.bodyText,
      priority: reply.priority || 3,
      importance: reply.importance || 'NORMAL',
    })
    return ApiResponseHelper.extractData(response)
  },

  /**
   * 메시지를 전달합니다.
   * @param forward 전달 정보
   * @returns 전달 메시지 정보
   */
  forwardMessage: async (forward: ForwardRequest): Promise<MessageDto> => {
    // 백엔드 MessageDto.ForwardRequest 형식과 정확히 일치
    const response = await apiClient.post<ApiResponse<MessageDto>>('/messages/forward', {
      originalMessageId: forward.originalMessageId,
      toAddresses: forward.toAddresses,
      ccAddresses: forward.ccAddresses || [],
      bccAddresses: forward.bccAddresses || [],
      subject: forward.subject,
      bodyText: forward.bodyText,
      bodyHtml: forward.bodyHtml || forward.bodyText,
      priority: forward.priority || 3,
      importance: forward.importance || 'NORMAL',
      labels: forward.labels || [],
      attachmentIds: forward.attachmentIds || [],
    })
    return ApiResponseHelper.extractData(response)
  },

  /**
   * 메시지 읽음 상태를 변경합니다.
   * @param messageId 메시지 ID
   * @param isRead 읽음 여부
   */
  markAsRead: async (messageId: string, isRead: boolean = true): Promise<void> => {
    await apiClient.patch(`/messages/${messageId}/read?isRead=${isRead}`)
  },

  /**
   * 메시지 중요 표시를 토글합니다.
   * @param messageId 메시지 ID
   * @param isStarred 중요 표시 여부
   */
  toggleStar: async (messageId: string, isStarred: boolean): Promise<void> => {
    await apiClient.patch(`/messages/${messageId}/star?isStarred=${isStarred}`)
  },

  /**
   * 메시지를 다른 메일박스로 이동합니다.
   * @param messageId 메시지 ID
   * @param targetMailboxId 대상 메일박스 ID
   */
  moveMessage: async (messageId: string, targetMailboxId: string): Promise<void> => {
    await apiClient.patch(`/messages/${messageId}/move?targetMailboxId=${targetMailboxId}`)
  },

  /**
   * 메시지를 삭제합니다.
   * @param messageId 메시지 ID
   * @param permanent 영구 삭제 여부
   */
  deleteMessage: async (messageId: string, permanent: boolean = false): Promise<void> => {
    await apiClient.delete(`/messages/${messageId}?permanent=${permanent}`)
  },

  /**
   * 메시지를 검색합니다.
   * @param keyword 검색 키워드
   * @param params 페이지네이션 파라미터
   * @returns 검색된 메시지 목록
   */
  searchMessages: async (
    keyword: string,
    params?: PageRequest
  ): Promise<PageResponse<MessageDto>> => {
    const response = await apiClient.get<ApiResponse<PageResponse<MessageDto>>>(
      '/messages/search',
      {
        params: { keyword, ...params },
      }
    )
    return ApiResponseHelper.extractPageData(response)
  },

  /**
   * 읽지 않은 메시지 개수를 조회합니다.
   * @returns 읽지 않은 메시지 개수
   */
  /**
   * 읽지 않은 메시지 개수를 조회합니다.
   * 백엔드는 Long을 직접 반환하므로 응답 타입 수정
   * @returns 읽지 않은 메시지 개수
   */
  getUnreadCount: async (): Promise<number> => {
    const response = await apiClient.get<ApiResponse<number>>('/messages/count/unread')
    return ApiResponseHelper.extractData(response)
  },
}

/**
 * 타입 안전성이 보장된 첨부파일 API
 */
export const typedAttachmentApi = {
  /**
   * 단일 파일을 업로드합니다.
   * @param file 업로드할 파일
   * @param messageId 메시지 ID (선택사항)
   * @returns 업로드 결과
   */
  uploadAttachment: async (file: File, messageId?: string): Promise<AttachmentDto> => {
    const formData = new FormData()
    formData.append('file', file)
    if (messageId) {
      formData.append('messageId', messageId)
    }

    const response = await apiClient.post<ApiResponse<AttachmentDto>>(
      '/attachments/upload',
      formData,
      {
        headers: {
          'Content-Type': 'multipart/form-data',
        },
      }
    )
    return ApiResponseHelper.extractData(response)
  },

  /**
   * 메시지의 첨부파일 목록을 조회합니다.
   * @param messageId 메시지 ID
   * @returns 첨부파일 목록
   */
  getAttachmentsByMessage: async (messageId: string): Promise<AttachmentDto[]> => {
    const response = await apiClient.get<ApiResponse<AttachmentDto[]>>(
      `/attachments/message/${messageId}`
    )
    return ApiResponseHelper.extractData(response)
  },

  /**
   * 첨부파일을 다운로드합니다.
   * @param attachmentId 첨부파일 ID
   * @returns 파일 Blob
   */
  downloadAttachment: async (attachmentId: string): Promise<Blob> => {
    const response = await apiClient.get(`/attachments/download/${attachmentId}`, {
      responseType: 'blob',
    })
    return response.data
  },

  /**
   * 첨부파일을 다운로드하고 자동으로 저장합니다.
   * @param attachmentId 첨부파일 ID
   * @param filename 저장할 파일명
   */
  downloadFile: async (attachmentId: string, filename: string): Promise<void> => {
    try {
      const response = await apiClient.get(`/attachments/${attachmentId}/download`, {
        responseType: 'blob',
        withCredentials: true,
      })

      // Blob 생성 및 다운로드
      const blob = new Blob([response.data], { type: response.headers['content-type'] })
      const url = window.URL.createObjectURL(blob)
      const link = document.createElement('a')
      link.href = url
      link.download = filename || 'download'
      document.body.appendChild(link)
      link.click()
      document.body.removeChild(link)
      window.URL.revokeObjectURL(url)
    } catch (error) {
      console.error('File download failed:', error)
      throw error
    }
  },

  /**
   * 첨부파일을 삭제합니다.
   * @param attachmentId 첨부파일 ID
   */
  deleteAttachment: async (attachmentId: string): Promise<void> => {
    await apiClient.delete(`/attachments/${attachmentId}`)
  },
}

/**
 * 타입 안전성이 보장된 사용자 API
 */
export const typedUserApi = {
  /**
   * 사용자 프로필을 조회합니다.
   * @returns 사용자 프로필
   */
  getProfile: async (): Promise<UserDto> => {
    const response = await apiClient.get<ApiResponse<UserDto>>('/users/profile')
    return ApiResponseHelper.extractData(response)
  },

  /**
   * 사용자 프로필을 업데이트합니다.
   * @param profile 업데이트할 프로필 정보
   * @returns 업데이트된 프로필
   */
  updateProfile: async (profile: Partial<UserDto>): Promise<UserDto> => {
    const response = await apiClient.put<ApiResponse<UserDto>>('/users/profile', profile)
    return ApiResponseHelper.extractData(response)
  },

  /**
   * 사용자를 검색합니다.
   * @param query 검색 키워드
   * @returns 검색된 사용자 목록
   */
  searchUsers: async (query: string): Promise<UserDto[]> => {
    const response = await apiClient.get<ApiResponse<UserDto[]>>('/users/search', {
      params: { q: query },
    })
    return ApiResponseHelper.extractData(response)
  },
}

/**
 * 통합 타입 안전 API 클라이언트
 * 모든 API를 하나의 객체로 통합하여 사용 편의성을 제공합니다.
 */
export const typedApi = {
  auth: typedAuthApi,
  mail: typedMailApi,
  attachment: typedAttachmentApi,
  user: typedUserApi,
  helper: ApiResponseHelper,
}

export default typedApi
