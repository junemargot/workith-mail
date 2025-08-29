/**
 * 타입 안전성이 보장된 템플릿 API 서비스
 *
 * OpenAPI 스펙에서 자동 생성된 타입들을 사용하여
 * 완전한 타입 안전성을 제공하는 템플릿 관련 API 클라이언트입니다.
 *
 * 지원하는 기능:
 * - 메일 템플릿 생성, 수정, 삭제
 * - 템플릿 카테고리 관리
 * - 템플릿 변수 처리
 * - 템플릿 미리보기
 * - 템플릿 공유 및 내보내기/가져오기
 */

import type { PageRequest, PageResponse } from '@/types/generated/common'
import type { TemplateCategory, TemplateDto } from '@/types/generated/models'
import { TypedApiClient } from './index'
import i18next from 'i18next'

/**
 * 템플릿 생성 요청 타입
 */
export interface CreateTemplateRequest {
  /** 템플릿 이름 */
  name: string
  /** 제목 템플릿 */
  subject: string
  /** 본문 템플릿 (텍스트) */
  bodyText: string
  /** 본문 템플릿 (HTML, 선택사항) */
  bodyHtml?: string
  /** 템플릿 카테고리 */
  category: TemplateCategory
  /** 활성화 여부 */
  isActive?: boolean
}

/**
 * 템플릿 수정 요청 타입
 */
export interface UpdateTemplateRequest {
  /** 템플릿 이름 */
  name?: string
  /** 제목 템플릿 */
  subject?: string
  /** 본문 템플릿 (텍스트) */
  bodyText?: string
  /** 본문 템플릿 (HTML) */
  bodyHtml?: string
  /** 템플릿 카테고리 */
  category?: TemplateCategory
  /** 활성화 여부 */
  isActive?: boolean
}

/**
 * 템플릿 검색 파라미터
 */
export interface TemplateSearchParams extends PageRequest {
  /** 카테고리 필터 */
  category?: TemplateCategory
  /** 활성화 상태 필터 */
  isActive?: boolean
  /** 검색 키워드 */
  keyword?: string
}

/**
 * 템플릿 미리보기 요청 타입
 */
export interface TemplatePreviewRequest {
  /** 제목 템플릿 */
  subject: string
  /** 본문 템플릿 (텍스트) */
  bodyText: string
  /** 본문 템플릿 (HTML, 선택사항) */
  bodyHtml?: string
  /** 변수 값들 */
  variables: Record<string, string>
  /** 미리보기 형식 */
  format: 'html' | 'text' | 'both'
}

/**
 * 템플릿 미리보기 응답 타입
 */
export interface TemplatePreviewResponse {
  /** 렌더링된 제목 */
  renderedSubject: string
  /** 렌더링된 본문 (텍스트) */
  renderedBodyText: string
  /** 렌더링된 본문 (HTML, 있는 경우) */
  renderedBodyHtml?: string
}

/**
 * 템플릿 적용 요청 타입
 */
export interface ApplyTemplateRequest {
  /** 템플릿 ID */
  templateId: string
  /** 변수 값들 */
  variables: Record<string, string>
  /** 수신자 정보 (자동 변수 생성용) */
  recipient?: {
    email: string
    name?: string
  }
}

/**
 * 템플릿 적용 응답 타입
 */
export interface ApplyTemplateResponse {
  /** 렌더링된 제목 */
  subject: string
  /** 렌더링된 본문 (텍스트) */
  bodyText: string
  /** 렌더링된 본문 (HTML) */
  bodyHtml?: string
  /** 사용된 변수들 */
  usedVariables: Record<string, string>
}

/**
 * 템플릿 통계 타입
 */
export interface TemplateStatistics {
  /** 전체 템플릿 수 */
  totalTemplates: number
  /** 활성화된 템플릿 수 */
  activeTemplates: number
  /** 카테고리별 템플릿 수 */
  templatesByCategory: Record<TemplateCategory, number>
  /** 사용 빈도가 높은 템플릿 목록 */
  mostUsedTemplates: Array<{
    templateId: string
    name: string
    usageCount: number
    category: TemplateCategory
  }>
  /** 최근 생성된 템플릿 목록 */
  recentTemplates: Array<{
    templateId: string
    name: string
    createdAt: string
  }>
}

/**
 * 템플릿 변수 정보 타입
 */
export interface TemplateVariable {
  /** 변수 이름 */
  name: string
  /** 변수 설명 */
  description?: string
  /** 기본값 */
  defaultValue?: string
  /** 필수 여부 */
  required: boolean
  /** 변수 타입 */
  type: 'string' | 'number' | 'date' | 'email'
}

/**
 * 템플릿 내보내기/가져오기 타입
 */
export interface TemplateExportData {
  /** 템플릿 정보 */
  template: Omit<TemplateDto, 'id' | 'createdAt' | 'updatedAt'>
  /** 변수 정보 */
  variables: TemplateVariable[]
  /** 내보내기 정보 */
  exportInfo: {
    exportedAt: string
    exportedBy: string
    version: string
  }
}

/**
 * 템플릿 API 서비스 클래스
 * OpenAPI operations를 기반으로 한 타입 안전한 템플릿 API 제공
 */
class TemplateApiService {
  // ==================== 템플릿 조회 ====================

  /**
   * 사용자의 모든 템플릿을 조회합니다.
   *
   * @param params 검색 및 페이지네이션 파라미터
   * @returns Promise<PageResponse<TemplateDto>> 템플릿 목록
   *
   * @example
   * ```typescript
   * const templates = await templateApiService.getTemplates({
   *   page: 0,
   *   size: 20,
   *   category: 'BUSINESS',
   *   isActive: true
   * })
   * ```
   */
  async getTemplates(params?: TemplateSearchParams): Promise<PageResponse<TemplateDto>> {
    return TypedApiClient.getPage<TemplateDto>('/templates', { params })
  }

  /**
   * 특정 템플릿의 상세 정보를 조회합니다.
   *
   * @param templateId 템플릿 ID
   * @returns Promise<TemplateDto> 템플릿 상세 정보
   */
  async getTemplate(templateId: string): Promise<TemplateDto> {
    return TypedApiClient.get<TemplateDto>(`/templates/${templateId}`)
  }

  /**
   * 활성화된 템플릿 목록을 조회합니다.
   *
   * @param category 카테고리 필터 (선택사항)
   * @returns Promise<TemplateDto[]> 활성화된 템플릿 목록
   */
  async getActiveTemplates(category?: TemplateCategory): Promise<TemplateDto[]> {
    const response = await this.getTemplates({ isActive: true, category })
    return response.content
  }

  /**
   * 특정 카테고리의 템플릿을 조회합니다.
   *
   * @param category 템플릿 카테고리
   * @returns Promise<TemplateDto[]> 카테고리별 템플릿 목록
   */
  async getTemplatesByCategory(category: TemplateCategory): Promise<TemplateDto[]> {
    const response = await this.getTemplates({ category })
    return response.content
  }

  // ==================== 템플릿 관리 ====================

  /**
   * 새로운 템플릿을 생성합니다.
   *
   * @param request 템플릿 생성 요청
   * @returns Promise<TemplateDto> 생성된 템플릿
   *
   * @example
   * ```typescript
   * const newTemplate = await templateApiService.createTemplate({
   *   name: '환영 메시지',
   *   subject: '{{companyName}}에 오신 것을 환영합니다, {{userName}}님!',
   *   bodyText: '안녕하세요 {{userName}}님, {{companyName}}에 가입해주셔서 감사합니다.',
   *   category: 'GENERAL',
   *   isActive: true
   * })
   * ```
   */
  async createTemplate(request: CreateTemplateRequest): Promise<TemplateDto> {
    const requestBody: CreateTemplateRequest = {
      name: request.name,
      subject: request.subject,
      bodyText: request.bodyText,
      bodyHtml: request.bodyHtml,
      category: request.category,
      isActive: request.isActive ?? true,
    }

    return TypedApiClient.post<TemplateDto, CreateTemplateRequest>('/templates', requestBody)
  }

  /**
   * 기존 템플릿을 수정합니다.
   *
   * @param templateId 템플릿 ID
   * @param request 템플릿 수정 요청
   * @returns Promise<TemplateDto> 수정된 템플릿
   */
  async updateTemplate(templateId: string, request: UpdateTemplateRequest): Promise<TemplateDto> {
    return TypedApiClient.put<TemplateDto, UpdateTemplateRequest>(
      `/templates/${templateId}`,
      request
    )
  }

  /**
   * 템플릿을 삭제합니다.
   *
   * @param templateId 템플릿 ID
   * @returns Promise<void>
   *
   * @example
   * ```typescript
   * await templateApiService.deleteTemplate('template-uuid')
   * console.log('템플릿이 삭제되었습니다.')
   * ```
   */
  async deleteTemplate(templateId: string): Promise<void> {
    return TypedApiClient.delete(`/templates/${templateId}`)
  }

  // ==================== 템플릿 상태 관리 ====================

  /**
   * 템플릿의 활성화 상태를 변경합니다.
   *
   * @param templateId 템플릿 ID
   * @param isActive 활성화 여부
   * @returns Promise<void>
   */
  async toggleActive(templateId: string, isActive: boolean): Promise<void> {
    return TypedApiClient.patch<void>(`/templates/${templateId}/active`, undefined, {
      params: { isActive },
    })
  }

  /**
   * 여러 템플릿의 활성화 상태를 일괄 변경합니다.
   *
   * @param templateIds 템플릿 ID 목록
   * @param isActive 활성화 여부
   * @returns Promise<void>
   */
  async bulkToggleActive(templateIds: string[], isActive: boolean): Promise<void> {
    return TypedApiClient.patch<void>('/templates/bulk/active', {
      templateIds,
      isActive,
    })
  }

  // ==================== 템플릿 미리보기 및 적용 ====================

  /**
   * 템플릿의 미리보기를 생성합니다.
   *
   * @param request 미리보기 요청
   * @returns Promise<TemplatePreviewResponse> 미리보기 결과
   *
   * @example
   * ```typescript
   * const preview = await templateApiService.previewTemplate({
   *   subject: '안녕하세요 {{name}}님',
   *   bodyText: '{{message}} 내용입니다.',
   *   variables: { name: '홍길동', message: '테스트' },
   *   format: 'both'
   * })
   * ```
   */
  async previewTemplate(request: TemplatePreviewRequest): Promise<TemplatePreviewResponse> {
    return TypedApiClient.post<TemplatePreviewResponse, TemplatePreviewRequest>(
      '/templates/preview',
      request
    )
  }

  /**
   * 템플릿을 메시지 작성에 적용합니다.
   *
   * @param request 템플릿 적용 요청
   * @returns Promise<ApplyTemplateResponse> 적용 결과
   *
   * @example
   * ```typescript
   * const appliedTemplate = await templateApiService.applyTemplate({
   *   templateId: 'template-uuid',
   *   variables: { userName: '홍길동', companyName: 'ABC Company' },
   *   recipient: { email: 'user@example.com', name: '홍길동' }
   * })
   * ```
   */
  async applyTemplate(request: ApplyTemplateRequest): Promise<ApplyTemplateResponse> {
    return TypedApiClient.post<ApplyTemplateResponse, ApplyTemplateRequest>(
      '/templates/apply',
      request
    )
  }

  // ==================== 템플릿 복사 및 내보내기/가져오기 ====================

  /**
   * 기존 템플릿을 복사하여 새 템플릿을 생성합니다.
   *
   * @param templateId 복사할 템플릿 ID
   * @param name 새 템플릿 이름
   * @returns Promise<TemplateDto> 복사된 템플릿
   */
  async copyTemplate(templateId: string, name: string): Promise<TemplateDto> {
    return TypedApiClient.post<TemplateDto>(`/templates/${templateId}/copy`, { name })
  }

  /**
   * 템플릿을 내보내기 형식으로 조회합니다.
   *
   * @param templateId 템플릿 ID
   * @returns Promise<TemplateExportData> 내보내기용 템플릿 데이터
   */
  async exportTemplate(templateId: string): Promise<TemplateExportData> {
    return TypedApiClient.get<TemplateExportData>(`/templates/${templateId}/export`)
  }

  /**
   * 템플릿을 가져옵니다.
   *
   * @param exportData 가져올 템플릿 데이터
   * @returns Promise<TemplateDto> 가져온 템플릿
   */
  async importTemplate(exportData: TemplateExportData): Promise<TemplateDto> {
    return TypedApiClient.post<TemplateDto, TemplateExportData>('/templates/import', exportData)
  }

  // ==================== 템플릿 변수 ====================

  /**
   * 템플릿에서 사용된 변수를 분석합니다.
   *
   * @param templateId 템플릿 ID
   * @returns Promise<TemplateVariable[]> 변수 목록
   */
  async analyzeTemplateVariables(templateId: string): Promise<TemplateVariable[]> {
    return TypedApiClient.get<TemplateVariable[]>(`/templates/${templateId}/variables`)
  }

  /**
   * 사용 가능한 시스템 변수 목록을 조회합니다.
   *
   * @returns Promise<TemplateVariable[]> 시스템 변수 목록
   */
  async getSystemVariables(): Promise<TemplateVariable[]> {
    return TypedApiClient.get<TemplateVariable[]>('/templates/system-variables')
  }

  // ==================== 통계 ====================

  /**
   * 템플릿 사용 통계를 조회합니다.
   *
   * @returns Promise<TemplateStatistics> 템플릿 통계
   */
  async getStatistics(): Promise<TemplateStatistics> {
    return TypedApiClient.get<TemplateStatistics>('/templates/statistics')
  }

  // ==================== 일괄 작업 ====================

  /**
   * 여러 템플릿을 일괄 삭제합니다.
   *
   * @param templateIds 삭제할 템플릿 ID 목록
   * @returns Promise<void>
   */
  async bulkDeleteTemplates(templateIds: string[]): Promise<void> {
    return TypedApiClient.delete('/templates/bulk', {
      data: { templateIds },
    })
  }

  /**
   * 여러 템플릿의 카테고리를 일괄 변경합니다.
   *
   * @param templateIds 템플릿 ID 목록
   * @param category 새 카테고리
   * @returns Promise<void>
   */
  async bulkUpdateCategory(templateIds: string[], category: TemplateCategory): Promise<void> {
    return TypedApiClient.patch<void>('/templates/bulk/category', {
      templateIds,
      category,
    })
  }

  // ==================== 유틸리티 메서드 ====================

  /**
   * 템플릿 카테고리를 한국어로 변환합니다.
   *
   * @param category 템플릿 카테고리
   * @returns string 한국어 카테고리 이름
   */
  getCategoryLabel(category: TemplateCategory): string {
    const categoryLabels: Record<TemplateCategory, string> = {
      GENERAL: i18next.t('common:categories.general'),
      BUSINESS: i18next.t('common:categories.business'),
      PERSONAL: i18next.t('common:categories.personal'),
      SYSTEM: i18next.t('common:categories.system'),
    }
    return categoryLabels[category] || category
  }

  /**
   * 템플릿 카테고리에 따른 아이콘을 반환합니다.
   *
   * @param category 템플릿 카테고리
   * @returns string 아이콘 이름
   */
  getCategoryIcon(category: TemplateCategory): string {
    const iconMap: Record<TemplateCategory, string> = {
      GENERAL: 'file-text',
      BUSINESS: 'briefcase',
      PERSONAL: 'user',
      SYSTEM: 'settings',
    }
    return iconMap[category] || 'file-text'
  }

  /**
   * 템플릿 내용에서 변수를 추출합니다.
   *
   * @param content 템플릿 내용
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

  /**
   * 템플릿 내용에서 변수를 실제 값으로 치환합니다.
   *
   * @param content 템플릿 내용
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
   * 템플릿 내용의 유효성을 검증합니다.
   *
   * @param subject 제목 템플릿
   * @param bodyText 본문 템플릿
   * @returns { valid: boolean; errors: string[] } 검증 결과
   */
  validateTemplateContent(subject: string, bodyText: string): { valid: boolean; errors: string[] } {
    const errors: string[] = []

    // 제목 검증
    if (!subject || subject.trim().length === 0) {
      errors.push(i18next.t('common:template.subjectRequired'))
    } else if (subject.length > 200) {
      errors.push(i18next.t('common:template.subjectTooLong'))
    }

    // 본문 검증
    if (!bodyText || bodyText.trim().length === 0) {
      errors.push(i18next.t('common:template.bodyRequired'))
    } else if (bodyText.length > 10000) {
      errors.push(i18next.t('common:template.bodyTooLong'))
    }

    // 변수 구문 검증
    const invalidVariables = /{{[^}]*}}/g
    const subjectMatches = subject.match(invalidVariables)
    const bodyMatches = bodyText.match(invalidVariables)

    if (subjectMatches) {
      subjectMatches.forEach((match) => {
        if (!/^{{\w+}}$/.test(match)) {
          errors.push(i18next.t('common:template.invalidSubjectVariable', { variable: match }))
        }
      })
    }

    if (bodyMatches) {
      bodyMatches.forEach((match) => {
        if (!/^{{\w+}}$/.test(match)) {
          errors.push(i18next.t('common:template.invalidBodyVariable', { variable: match }))
        }
      })
    }

    return {
      valid: errors.length === 0,
      errors,
    }
  }

  /**
   * 템플릿을 JSON 파일로 다운로드합니다.
   *
   * @param template 다운로드할 템플릿
   * @param filename 파일명 (선택사항)
   */
  async downloadTemplateAsJson(template: TemplateDto, filename?: string): Promise<void> {
    const exportData = await this.exportTemplate(template.id)
    const dataStr = JSON.stringify(exportData, null, 2)
    const dataUri = `data:application/json;charset=utf-8,${encodeURIComponent(dataStr)}`

    const exportFileDefaultName = filename || `template-${template.name.replace(/\s+/g, '-')}.json`

    const linkElement = document.createElement('a')
    linkElement.setAttribute('href', dataUri)
    linkElement.setAttribute('download', exportFileDefaultName)
    linkElement.click()
  }

  /**
   * JSON 파일에서 템플릿을 읽어옵니다.
   *
   * @param file JSON 파일
   * @returns Promise<TemplateExportData> 템플릿 데이터
   */
  readTemplateFromJson(file: File): Promise<TemplateExportData> {
    return new Promise((resolve, reject) => {
      const reader = new FileReader()
      reader.onload = (e) => {
        try {
          const json = JSON.parse(e.target?.result as string) as TemplateExportData
          resolve(json)
        } catch (_error) {
          reject(new Error(i18next.t('common:file.invalidTemplate')))
        }
      }
      reader.onerror = () => reject(new Error(i18next.t('common:file.readError')))
      reader.readAsText(file)
    })
  }

  /**
   * 템플릿이 활성화되어 있는지 확인합니다.
   *
   * @param template 템플릿 객체
   * @returns boolean 활성화 여부
   */
  isActive(template: TemplateDto): boolean {
    return template.isActive
  }
}

/**
 * 템플릿 API 서비스 인스턴스
 * 애플리케이션 전체에서 사용할 수 있는 싱글톤 인스턴스
 */
export const templateApiService = new TemplateApiService()

/**
 * 기본 내보내기 (하위 호환성을 위해 유지)
 */
export default templateApiService

/**
 * 타입 내보내기 (중복 export 제거)
 */
