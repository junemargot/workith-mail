/**
 * 타입 안전성이 보장된 서명 API 서비스
 *
 * OpenAPI 스펙에서 자동 생성된 타입들을 사용하여
 * 완전한 타입 안전성을 제공하는 서명 관련 API 클라이언트입니다.
 *
 * 지원하는 기능:
 * - 이메일 서명 생성, 수정, 삭제
 * - 기본 서명 설정
 * - 서명 활성화/비활성화
 * - 서명 템플릿 관리
 * - HTML/텍스트 서명 지원
 */

import type { PageRequest, PageResponse } from '@/types/generated/common'
import type { SignatureDto } from '@/types/generated/models'
import { TypedApiClient } from './index'

/**
 * 서명 생성 요청 타입
 */
export interface CreateSignatureRequest {
  /** 서명 이름 */
  name: string
  /** 서명 내용 (HTML) */
  content: string
  /** 기본 서명 여부 */
  isDefault?: boolean
  /** 활성화 여부 */
  isActive?: boolean
}

/**
 * 서명 수정 요청 타입
 */
export interface UpdateSignatureRequest {
  /** 서명 이름 */
  name?: string
  /** 서명 내용 (HTML) */
  content?: string
  /** 기본 서명 여부 */
  isDefault?: boolean
  /** 활성화 여부 */
  isActive?: boolean
}

/**
 * 서명 검색 파라미터
 */
export interface SignatureSearchParams extends PageRequest {
  /** 활성화 상태 필터 */
  isActive?: boolean
  /** 기본 서명 필터 */
  isDefault?: boolean
  /** 검색 키워드 */
  keyword?: string
}

/**
 * 서명 통계 타입
 */
export interface SignatureStatistics {
  /** 전체 서명 수 */
  totalSignatures: number
  /** 활성화된 서명 수 */
  activeSignatures: number
  /** 기본 서명 ID */
  defaultSignatureId?: string
  /** 사용 빈도가 높은 서명 목록 */
  mostUsedSignatures: Array<{
    signatureId: string
    name: string
    usageCount: number
  }>
}

/**
 * 서명 미리보기 요청 타입
 */
export interface SignaturePreviewRequest {
  /** 서명 내용 (HTML) */
  content: string
  /** 미리보기 형식 */
  format: 'html' | 'text'
}

/**
 * 서명 미리보기 응답 타입
 */
export interface SignaturePreviewResponse {
  /** HTML 미리보기 */
  htmlPreview: string
  /** 텍스트 미리보기 */
  textPreview: string
}

/**
 * 서명 템플릿 타입
 */
export interface SignatureTemplate {
  /** 템플릿 ID */
  id: string
  /** 템플릿 이름 */
  name: string
  /** 템플릿 내용 */
  content: string
  /** 템플릿 카테고리 */
  category: 'business' | 'personal' | 'creative' | 'minimal'
  /** 미리보기 이미지 URL */
  previewImageUrl?: string
  /** 설명 */
  description?: string
}

/**
 * 서명 API 서비스 클래스
 * OpenAPI operations를 기반으로 한 타입 안전한 서명 API 제공
 */
class SignatureApiService {
  // ==================== 서명 조회 ====================

  /**
   * 사용자의 모든 서명을 조회합니다.
   *
   * @param params 검색 및 페이지네이션 파라미터
   * @returns Promise<PageResponse<SignatureDto>> 서명 목록
   *
   * @example
   * ```typescript
   * const signatures = await signatureApiService.getSignatures({
   *   page: 0,
   *   size: 20,
   *   isActive: true
   * })
   * ```
   */
  async getSignatures(params?: SignatureSearchParams): Promise<PageResponse<SignatureDto>> {
    return TypedApiClient.getPage<SignatureDto>('/signatures', { params })
  }

  /**
   * 특정 서명의 상세 정보를 조회합니다.
   *
   * @param signatureId 서명 ID
   * @returns Promise<SignatureDto> 서명 상세 정보
   */
  async getSignature(signatureId: string): Promise<SignatureDto> {
    return TypedApiClient.get<SignatureDto>(`/signatures/${signatureId}`)
  }

  /**
   * 활성화된 서명 목록을 조회합니다.
   *
   * @returns Promise<SignatureDto[]> 활성화된 서명 목록
   */
  async getActiveSignatures(): Promise<SignatureDto[]> {
    const response = await this.getSignatures({ isActive: true })
    return response.content
  }

  /**
   * 기본 서명을 조회합니다.
   *
   * @returns Promise<SignatureDto | null> 기본 서명 (없으면 null)
   *
   * @example
   * ```typescript
   * const defaultSignature = await signatureApiService.getDefaultSignature()
   * if (defaultSignature) {
   *   console.log('기본 서명:', defaultSignature.name)
   * }
   * ```
   */
  async getDefaultSignature(): Promise<SignatureDto | null> {
    try {
      return await TypedApiClient.get<SignatureDto>('/signatures/default')
    } catch (_error) {
      // 기본 서명이 없는 경우 null 반환
      return null
    }
  }

  // ==================== 서명 관리 ====================

  /**
   * 새로운 서명을 생성합니다.
   *
   * @param request 서명 생성 요청
   * @returns Promise<SignatureDto> 생성된 서명
   *
   * @example
   * ```typescript
   * const newSignature = await signatureApiService.createSignature({
   *   name: '비즈니스 서명',
   *   content: '<p>감사합니다.<br>홍길동</p>',
   *   isDefault: true,
   *   isActive: true
   * })
   * ```
   */
  async createSignature(request: CreateSignatureRequest): Promise<SignatureDto> {
    const requestBody: CreateSignatureRequest = {
      name: request.name,
      content: request.content,
      isDefault: request.isDefault ?? false,
      isActive: request.isActive ?? true,
    }

    return TypedApiClient.post<SignatureDto, CreateSignatureRequest>('/signatures', requestBody)
  }

  /**
   * 기존 서명을 수정합니다.
   *
   * @param signatureId 서명 ID
   * @param request 서명 수정 요청
   * @returns Promise<SignatureDto> 수정된 서명
   */
  async updateSignature(
    signatureId: string,
    request: UpdateSignatureRequest
  ): Promise<SignatureDto> {
    return TypedApiClient.put<SignatureDto, UpdateSignatureRequest>(
      `/signatures/${signatureId}`,
      request
    )
  }

  /**
   * 서명을 삭제합니다.
   *
   * @param signatureId 서명 ID
   * @returns Promise<void>
   *
   * @example
   * ```typescript
   * await signatureApiService.deleteSignature('signature-uuid')
   * console.log('서명이 삭제되었습니다.')
   * ```
   */
  async deleteSignature(signatureId: string): Promise<void> {
    return TypedApiClient.delete(`/signatures/${signatureId}`)
  }

  // ==================== 서명 상태 관리 ====================

  /**
   * 서명을 기본 서명으로 설정합니다.
   *
   * @param signatureId 서명 ID
   * @returns Promise<void>
   *
   * @example
   * ```typescript
   * await signatureApiService.setAsDefault('signature-uuid')
   * console.log('기본 서명이 설정되었습니다.')
   * ```
   */
  async setAsDefault(signatureId: string): Promise<void> {
    return TypedApiClient.patch<void>(`/signatures/${signatureId}/default`)
  }

  /**
   * 서명의 활성화 상태를 변경합니다.
   *
   * @param signatureId 서명 ID
   * @param isActive 활성화 여부
   * @returns Promise<void>
   */
  async toggleActive(signatureId: string, isActive: boolean): Promise<void> {
    return TypedApiClient.patch<void>(`/signatures/${signatureId}/active`, undefined, {
      params: { isActive },
    })
  }

  /**
   * 여러 서명의 활성화 상태를 일괄 변경합니다.
   *
   * @param signatureIds 서명 ID 목록
   * @param isActive 활성화 여부
   * @returns Promise<void>
   */
  async bulkToggleActive(signatureIds: string[], isActive: boolean): Promise<void> {
    return TypedApiClient.patch<void>('/signatures/bulk/active', {
      signatureIds,
      isActive,
    })
  }

  // ==================== 서명 미리보기 ====================

  /**
   * 서명의 미리보기를 생성합니다.
   *
   * @param request 미리보기 요청
   * @returns Promise<SignaturePreviewResponse> 미리보기 결과
   *
   * @example
   * ```typescript
   * const preview = await signatureApiService.previewSignature({
   *   content: '<p>감사합니다.<br>{{name}}</p>',
   *   format: 'html'
   * })
   * console.log('HTML 미리보기:', preview.htmlPreview)
   * ```
   */
  async previewSignature(request: SignaturePreviewRequest): Promise<SignaturePreviewResponse> {
    return TypedApiClient.post<SignaturePreviewResponse, SignaturePreviewRequest>(
      '/signatures/preview',
      request
    )
  }

  // ==================== 서명 템플릿 ====================

  /**
   * 사용 가능한 서명 템플릿 목록을 조회합니다.
   *
   * @returns Promise<SignatureTemplate[]> 서명 템플릿 목록
   */
  async getSignatureTemplates(): Promise<SignatureTemplate[]> {
    return TypedApiClient.get<SignatureTemplate[]>('/signatures/templates')
  }

  /**
   * 특정 카테고리의 서명 템플릿을 조회합니다.
   *
   * @param category 템플릿 카테고리
   * @returns Promise<SignatureTemplate[]> 카테고리별 템플릿 목록
   */
  async getTemplatesByCategory(
    category: SignatureTemplate['category']
  ): Promise<SignatureTemplate[]> {
    return TypedApiClient.get<SignatureTemplate[]>('/signatures/templates', {
      params: { category },
    })
  }

  /**
   * 템플릿으로부터 서명을 생성합니다.
   *
   * @param templateId 템플릿 ID
   * @param name 서명 이름
   * @param variables 템플릿 변수 (선택사항)
   * @returns Promise<SignatureDto> 생성된 서명
   */
  async createFromTemplate(
    templateId: string,
    name: string,
    variables?: Record<string, string>
  ): Promise<SignatureDto> {
    return TypedApiClient.post<SignatureDto>(`/signatures/templates/${templateId}/create`, {
      name,
      variables: variables || {},
    })
  }

  // ==================== 통계 ====================

  /**
   * 서명 사용 통계를 조회합니다.
   *
   * @returns Promise<SignatureStatistics> 서명 통계
   */
  async getStatistics(): Promise<SignatureStatistics> {
    return TypedApiClient.get<SignatureStatistics>('/signatures/statistics')
  }

  // ==================== 일괄 작업 ====================

  /**
   * 여러 서명을 일괄 삭제합니다.
   *
   * @param signatureIds 삭제할 서명 ID 목록
   * @returns Promise<void>
   */
  async bulkDeleteSignatures(signatureIds: string[]): Promise<void> {
    return TypedApiClient.delete('/signatures/bulk', {
      data: { signatureIds },
    })
  }

  /**
   * 서명을 복사합니다.
   *
   * @param signatureId 복사할 서명 ID
   * @param name 새 서명 이름
   * @returns Promise<SignatureDto> 복사된 서명
   */
  async copySignature(signatureId: string, name: string): Promise<SignatureDto> {
    return TypedApiClient.post<SignatureDto>(`/signatures/${signatureId}/copy`, { name })
  }

  // ==================== 유틸리티 메서드 ====================

  /**
   * HTML 서명을 텍스트로 변환합니다.
   *
   * @param htmlContent HTML 내용
   * @returns string 텍스트 내용
   */
  htmlToText(htmlContent: string): string {
    // HTML 태그 제거 및 기본적인 텍스트 변환
    const temp = document.createElement('div')
    temp.innerHTML = htmlContent
    return temp.textContent || temp.innerText || ''
  }

  /**
   * 서명 내용에서 변수를 실제 값으로 치환합니다.
   *
   * @param content 서명 내용
   * @param variables 치환할 변수들
   * @returns string 치환된 내용
   */
  replaceVariables(content: string, variables: Record<string, string>): string {
    let result = content
    Object.entries(variables).forEach(([key, value]) => {
      const regex = new RegExp(`{{${key}}}`, 'g')
      result = result.replace(regex, value)
    })
    return result
  }

  /**
   * 서명이 기본 서명인지 확인합니다.
   *
   * @param signature 서명 객체
   * @returns boolean 기본 서명 여부
   */
  isDefault(signature: SignatureDto): boolean {
    return signature.isDefault
  }

  /**
   * 서명이 활성화되어 있는지 확인합니다.
   *
   * @param signature 서명 객체
   * @returns boolean 활성화 여부
   */
  isActive(signature: SignatureDto): boolean {
    return signature.isActive
  }

  /**
   * 서명 내용의 길이를 검증합니다.
   *
   * @param content 서명 내용
   * @param maxLength 최대 길이 (기본값: 2000자)
   * @returns boolean 유효성 여부
   */
  validateContentLength(content: string, maxLength: number = 2000): boolean {
    // HTML 태그를 제외한 실제 텍스트 길이 검사
    const textContent = this.htmlToText(content)
    return textContent.length <= maxLength
  }

  /**
   * 서명 이름의 유효성을 검증합니다.
   *
   * @param name 서명 이름
   * @returns { valid: boolean; error?: string } 검증 결과
   */
  validateSignatureName(name: string): { valid: boolean; error?: string } {
    if (!name || name.trim().length === 0) {
      return { valid: false, error: '서명 이름을 입력해주세요.' }
    }

    if (name.length > 100) {
      return { valid: false, error: '서명 이름은 100자를 초과할 수 없습니다.' }
    }

    // 특수문자 제한
    const invalidChars = /[<>"/\\|?*]/
    if (invalidChars.test(name)) {
      return { valid: false, error: '서명 이름에는 특수문자를 사용할 수 없습니다.' }
    }

    return { valid: true }
  }

  /**
   * 서명 내용에서 사용된 변수를 추출합니다.
   *
   * @param content 서명 내용
   * @returns string[] 변수 목록
   */
  extractVariables(content: string): string[] {
    const variableRegex = /{{(\w+)}}/g
    const variables: string[] = []
    let match: RegExpExecArray | null

    while ((match = variableRegex.exec(content)) !== null) {
      if (!variables.includes(match[1])) {
        variables.push(match[1])
      }
    }

    return variables
  }
}

/**
 * 서명 API 서비스 인스턴스
 * 애플리케이션 전체에서 사용할 수 있는 싱글톤 인스턴스
 */
export const signatureApiService = new SignatureApiService()

/**
 * 기본 내보내기 (하위 호환성을 위해 유지)
 */
export default signatureApiService

/**
 * 타입 내보내기 (중복 export 제거)
 */
