/**
 * 타입 안전성이 보장된 통합 API 클라이언트
 *
 * 이 파일은 OpenAPI 스펙에서 자동 생성된 타입들을 사용하여
 * 완전한 타입 안전성을 제공하는 API 클라이언트를 구현합니다.
 *
 * 주요 특징:
 * - OpenAPI 스펙 기반 완전한 타입 안전성
 * - Axios 인터셉터를 통한 인증 및 에러 처리
 * - 한국어 에러 메시지 지원
 * - 모든 API 엔드포인트의 중앙 집중 관리
 * - IntelliSense 완전 지원
 */

import type { AxiosResponse } from 'axios'
import type {
  ApiErrorResponse,
  ApiResponse,
  ApiSuccessResponse,
  PageRequest,
  PageResponse,
  TokenInfo,
} from '@/types/generated/common'
import i18next from 'i18next'
import type {
  AttachmentDto,
  FilterDto,
  ForwardRequest,
  MailboxDto,
  MessageDto,
  NotificationDto,
  ReplyRequest,
  SendMessageRequest,
  SignatureDto,
  TemplateDto,
  UserDto,
} from '@/types/generated/models'
import { apiClient } from '../apiClient'

/**
 * API 응답 처리 유틸리티 클래스
 * 백엔드 응답 형식에 맞춰 타입 안전한 데이터 추출을 제공합니다.
 */
export class ApiResponseHelper {
  /**
   * 성공 응답에서 데이터를 안전하게 추출합니다.
   * @param response Axios 응답 객체
   * @returns 타입이 보장된 데이터
   */
  static extractData<T>(response: AxiosResponse<ApiSuccessResponse<T>>): T {
    if (response.data.success) {
      return response.data.data
    }
    throw new Error(response.data.message || i18next.t('common:errors.unknown'))
  }

  /**
   * 페이지네이션 응답을 처리합니다.
   * @param response Axios 응답 객체
   * @returns 페이지네이션 데이터
   */
  static extractPageData<T>(
    response: AxiosResponse<ApiSuccessResponse<PageResponse<T>>>
  ): PageResponse<T> {
    return ApiResponseHelper.extractData(response)
  }

  /**
   * void 응답을 처리합니다.
   * @param response Axios 응답 객체
   */
  static extractVoid(response: AxiosResponse<ApiSuccessResponse<void>>): void {
    if (!response.data.success) {
      throw new Error(response.data.message || i18next.t('common:errors.requestFailed'))
    }
  }

  /**
   * 에러 응답을 처리하고 한글 메시지를 반환합니다.
   * @param error API 에러
   * @returns 사용자 친화적인 에러 메시지
   */
  static handleError(error: any): string {
    // 백엔드에서 반환하는 구조화된 에러 메시지 확인
    if (error.response?.data) {
      const errorData = error.response.data as ApiErrorResponse
      if (!errorData.success && errorData.message) {
        return errorData.message
      }
    }

    // HTTP 상태 코드에 따른 기본 메시지
    const status = error.response?.status
    switch (status) {
      case 400:
        return i18next.t('common:errors.badRequest')
      case 401:
        return i18next.t('common:errors.unauthorized')
      case 403:
        return i18next.t('common:errors.forbidden')
      case 404:
        return i18next.t('common:errors.notFound')
      case 409:
        return i18next.t('common:errors.conflict')
      case 422:
        return i18next.t('common:errors.unprocessableEntity')
      case 429:
        return i18next.t('common:errors.tooManyRequests')
      case 500:
        return i18next.t('common:errors.internalServerError')
      case 502:
        return i18next.t('common:errors.badGateway')
      case 503:
        return i18next.t('common:errors.serviceUnavailable')
      default:
        return error.message || i18next.t('common:errors.unknown')
    }
  }

  /**
   * API 응답의 성공 여부를 확인합니다.
   * @param response API 응답
   * @returns 성공 여부
   */
  static isSuccessResponse<T>(response: ApiResponse<T>): response is ApiSuccessResponse<T> {
    return response.success === true
  }

  /**
   * API 응답의 에러 여부를 확인합니다.
   * @param response API 응답
   * @returns 에러 여부
   */
  static isErrorResponse(response: ApiResponse<any>): response is ApiErrorResponse {
    return response.success === false
  }
}

/**
 * 타입 안전한 API 요청 래퍼
 * OpenAPI operations를 기반으로 타입 안전한 API 호출을 제공합니다.
 */
export class TypedApiClient {
  /**
   * GET 요청을 수행합니다.
   * @param url 요청 URL
   * @param config 요청 설정
   * @returns 타입이 보장된 응답 데이터
   */
  static async get<T>(url: string, config?: Parameters<typeof apiClient.get>[1]): Promise<T> {
    const response = await apiClient.get<ApiSuccessResponse<T>>(url, config)
    return ApiResponseHelper.extractData(response)
  }

  /**
   * POST 요청을 수행합니다.
   * @param url 요청 URL
   * @param data 요청 데이터
   * @param config 요청 설정
   * @returns 타입이 보장된 응답 데이터
   */
  static async post<T, D = any>(
    url: string,
    data?: D,
    config?: Parameters<typeof apiClient.post>[2]
  ): Promise<T> {
    const response = await apiClient.post<ApiSuccessResponse<T>>(url, data, config)
    return ApiResponseHelper.extractData(response)
  }

  /**
   * PUT 요청을 수행합니다.
   * @param url 요청 URL
   * @param data 요청 데이터
   * @param config 요청 설정
   * @returns 타입이 보장된 응답 데이터
   */
  static async put<T, D = any>(
    url: string,
    data?: D,
    config?: Parameters<typeof apiClient.put>[2]
  ): Promise<T> {
    const response = await apiClient.put<ApiSuccessResponse<T>>(url, data, config)
    return ApiResponseHelper.extractData(response)
  }

  /**
   * PATCH 요청을 수행합니다.
   * @param url 요청 URL
   * @param data 요청 데이터
   * @param config 요청 설정
   * @returns 타입이 보장된 응답 데이터
   */
  static async patch<T, D = any>(
    url: string,
    data?: D,
    config?: Parameters<typeof apiClient.patch>[2]
  ): Promise<T> {
    const response = await apiClient.patch<ApiSuccessResponse<T>>(url, data, config)
    return ApiResponseHelper.extractData(response)
  }

  /**
   * DELETE 요청을 수행합니다.
   * @param url 요청 URL
   * @param config 요청 설정
   * @returns void
   */
  static async delete(url: string, config?: Parameters<typeof apiClient.delete>[1]): Promise<void> {
    const response = await apiClient.delete<ApiSuccessResponse<void>>(url, config)
    ApiResponseHelper.extractVoid(response)
  }

  /**
   * 페이지네이션된 GET 요청을 수행합니다.
   * @param url 요청 URL
   * @param config 요청 설정
   * @returns 페이지네이션된 응답 데이터
   */
  static async getPage<T>(
    url: string,
    config?: Parameters<typeof apiClient.get>[1]
  ): Promise<PageResponse<T>> {
    const response = await apiClient.get<ApiSuccessResponse<PageResponse<T>>>(url, config)
    return ApiResponseHelper.extractPageData(response)
  }

  /**
   * Blob 데이터를 받는 GET 요청을 수행합니다.
   * @param url 요청 URL
   * @param config 요청 설정
   * @returns Blob 데이터
   */
  static async getBlob(url: string, config?: Parameters<typeof apiClient.get>[1]): Promise<Blob> {
    const response = await apiClient.get(url, {
      ...config,
      responseType: 'blob',
    })
    return response.data
  }
}

/**
 * 메시지 쿼리 파라미터 타입
 * OpenAPI operations에서 파생된 타입 안전한 파라미터
 */
export interface MessageQueryParams extends PageRequest {
  mailboxId?: string
  sortBy?: string
  sortDir?: 'asc' | 'desc'
}

/**
 * 검색 파라미터 타입
 */
export interface SearchParams extends PageRequest {
  keyword: string
}

import { attachmentApiService } from './attachmentApi'
// 서비스별 API 클라이언트들을 import하여 통합
import { authApiService } from './authApi'
import { filterApiService } from './filterApi'
import { mailApiService } from './mailApi'
import { notificationApiService } from './notificationApi'
import { signatureApiService } from './signatureApi'
import { templateApiService } from './templateApi'

// 개별 서비스들을 다시 export
export {
  authApiService,
  mailApiService,
  attachmentApiService,
  filterApiService,
  notificationApiService,
  signatureApiService,
  templateApiService,
}

/**
 * 통합 API 클라이언트 객체
 * 모든 API 서비스를 하나의 객체로 통합하여 사용 편의성을 제공합니다.
 *
 * @example
 * ```typescript
 * import { api } from '@/services/api'
 *
 * // 인증
 * const user = await api.auth.getCurrentUser()
 *
 * // 메일
 * const messages = await api.mail.getMessages({ page: 0, size: 20 })
 *
 * // 첨부파일
 * const attachment = await api.attachment.uploadAttachment(file)
 *
 * // 필터
 * const filters = await api.filter.getUserFilters()
 *
 * // 알림
 * const notifications = await api.notification.getNotifications()
 *
 * // 서명
 * const signatures = await api.signature.getSignatures()
 *
 * // 템플릿
 * const templates = await api.template.getTemplates()
 * ```
 */
export const api = {
  /** 인증 관련 API */
  auth: authApiService,
  /** 메일 관련 API */
  mail: mailApiService,
  /** 첨부파일 관련 API */
  attachment: attachmentApiService,
  /** 필터 관련 API */
  filter: filterApiService,
  /** 알림 관련 API */
  notification: notificationApiService,
  /** 서명 관련 API */
  signature: signatureApiService,
  /** 템플릿 관련 API */
  template: templateApiService,
  /** 유틸리티 */
  helper: ApiResponseHelper,
} as const

/**
 * 기본 내보내기 (통합 API 객체)
 */
export default api

// 타입들을 re-export
export type {
  ApiResponse,
  ApiSuccessResponse,
  ApiErrorResponse,
  PageRequest,
  PageResponse,
  TokenInfo,
  UserDto,
  MailboxDto,
  MessageDto,
  AttachmentDto,
  SendMessageRequest,
  ReplyRequest,
  ForwardRequest,
  FilterDto,
  TemplateDto,
  SignatureDto,
  NotificationDto,
}
