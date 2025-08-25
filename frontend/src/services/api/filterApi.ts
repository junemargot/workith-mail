/**
 * 타입 안전성이 보장된 필터 API 서비스
 *
 * OpenAPI 스펙에서 자동 생성된 타입들을 사용하여
 * 완전한 타입 안전성을 제공하는 필터 관련 API 클라이언트입니다.
 *
 * 지원하는 기능:
 * - 메일 필터 생성, 수정, 삭제
 * - 필터 조건 및 액션 관리
 * - 필터 우선순위 설정
 * - 필터 테스트 및 검증
 * - 필터 내보내기/가져오기
 * - 필터 사용 통계
 */

import type { FilterAction, FilterCriteria, FilterDto } from '@/types/generated/models'
import { TypedApiClient } from './index'
import i18next from 'i18next'

/**
 * 필터 생성 요청 타입
 */
export interface CreateFilterRequest {
  /** 필터 이름 */
  name: string
  /** 필터 조건 */
  criteria: FilterCriteria
  /** 필터 액션 목록 */
  actions: FilterAction[]
  /** 활성화 여부 (기본값: true) */
  isActive?: boolean
}

/**
 * 필터 수정 요청 타입
 */
export interface UpdateFilterRequest {
  /** 필터 이름 */
  name?: string
  /** 필터 조건 */
  criteria?: FilterCriteria
  /** 필터 액션 목록 */
  actions?: FilterAction[]
  /** 활성화 여부 */
  isActive?: boolean
}

/**
 * 필터 우선순위 변경 요청 타입
 */
export interface FilterPriorityUpdate {
  /** 필터 ID */
  filterId: string
  /** 새로운 우선순위 */
  priority: number
}

/**
 * 필터 상태 일괄 변경 요청 타입
 */
export interface BulkStatusUpdateRequest {
  /** 필터 ID 목록 */
  filterIds: string[]
  /** 활성화 여부 */
  isActive: boolean
}

/**
 * 필터 테스트 요청 타입
 */
export interface FilterTestRequest {
  /** 테스트할 메시지 ID (선택사항) */
  messageId?: string
  /** 테스트할 가상 메시지 데이터 (선택사항) */
  testMessage?: {
    subject: string
    fromAddress: string
    toAddresses: string[]
    bodyText: string
    hasAttachments: boolean
  }
}

/**
 * 필터 테스트 결과 타입
 */
export interface FilterTestResult {
  /** 필터 조건에 일치하는지 여부 */
  matches: boolean
  /** 실행될 액션 목록 */
  actions: FilterAction[]
  /** 테스트 실행 시간 */
  executionTimeMs: number
  /** 상세 결과 */
  details?: {
    criteriaResult: boolean
    matchedFields: string[]
    failedFields: string[]
  }
}

/**
 * 필터 요약 정보 타입
 */
export interface FilterSummary {
  /** 필터 ID */
  id: string
  /** 필터 이름 */
  name: string
  /** 활성화 여부 */
  isActive: boolean
  /** 우선순위 */
  priority: number
  /** 실행 횟수 */
  executionCount: number
  /** 마지막 실행 시간 */
  lastExecutedAt?: string
  /** 생성 시간 */
  createdAt: string
  /** 수정 시간 */
  updatedAt: string
}

/**
 * 필터 메타데이터 타입
 */
export interface FilterMetadata {
  /** 사용 가능한 조건 필드 */
  criteriaFields: Array<{
    field: string
    label: string
    type: 'string' | 'boolean' | 'number'
    operators: string[]
  }>
  /** 사용 가능한 연산자 */
  operators: Array<{
    operator: string
    label: string
    supportedTypes: string[]
  }>
  /** 사용 가능한 액션 타입 */
  actionTypes: Array<{
    type: string
    label: string
    requiresValue: boolean
    valueType?: string
  }>
}

/**
 * 필터 사용 통계 타입
 */
export interface FilterStatistics {
  /** 전체 필터 수 */
  totalFilters: number
  /** 활성화된 필터 수 */
  activeFilters: number
  /** 최근 24시간 실행 횟수 */
  executionsLast24h: number
  /** 최근 7일 실행 횟수 */
  executionsLast7d: number
  /** 가장 많이 실행된 필터 목록 */
  topExecutedFilters: Array<{
    filterId: string
    name: string
    executionCount: number
  }>
}

/**
 * 필터 API 서비스 클래스
 * OpenAPI operations를 기반으로 한 타입 안전한 필터 API 제공
 */
class FilterApiService {
  // ==================== 필터 메타데이터 ====================

  /**
   * 필터 메타데이터를 조회합니다.
   * 조건 타입, 연산자, 액션 타입 등의 정보를 반환합니다.
   *
   * @returns Promise<FilterMetadata> 필터 메타데이터
   *
   * @example
   * ```typescript
   * const metadata = await filterApiService.getFilterMetadata()
   * console.log('사용 가능한 조건 필드:', metadata.criteriaFields)
   * ```
   */
  async getFilterMetadata(): Promise<FilterMetadata> {
    return TypedApiClient.get<FilterMetadata>('/filters/metadata')
  }

  // ==================== 필터 조회 ====================

  /**
   * 사용자의 모든 필터를 조회합니다.
   *
   * @returns Promise<FilterSummary[]> 필터 목록
   *
   * @example
   * ```typescript
   * const filters = await filterApiService.getUserFilters()
   * const activeFilters = filters.filter(f => f.isActive)
   * ```
   */
  async getUserFilters(): Promise<FilterSummary[]> {
    return TypedApiClient.get<FilterSummary[]>('/filters')
  }

  /**
   * 필터 상세 정보를 조회합니다.
   *
   * @param filterId 필터 ID
   * @returns Promise<FilterDto> 필터 상세 정보
   *
   * @example
   * ```typescript
   * const filter = await filterApiService.getFilter('filter-uuid')
   * console.log('필터 조건:', filter.criteria)
   * ```
   */
  async getFilter(filterId: string): Promise<FilterDto> {
    return TypedApiClient.get<FilterDto>(`/filters/${filterId}`)
  }

  // ==================== 필터 관리 ====================

  /**
   * 새로운 필터를 생성합니다.
   *
   * @param request 필터 생성 요청
   * @returns Promise<FilterDto> 생성된 필터 정보
   *
   * @example
   * ```typescript
   * const newFilter = await filterApiService.createFilter({
   *   name: '중요 메일 필터',
   *   criteria: {
   *     field: 'SUBJECT',
   *     operator: 'CONTAINS',
   *     value: '중요'
   *   },
   *   actions: [{
   *     type: 'MARK_AS_STARRED',
   *     value: undefined
   *   }]
   * })
   * ```
   */
  async createFilter(request: CreateFilterRequest): Promise<FilterDto> {
    const requestBody: CreateFilterRequest = {
      name: request.name,
      criteria: request.criteria,
      actions: request.actions,
      isActive: request.isActive ?? true,
    }

    return TypedApiClient.post<FilterDto, CreateFilterRequest>('/filters', requestBody)
  }

  /**
   * 기존 필터를 수정합니다.
   *
   * @param filterId 필터 ID
   * @param request 필터 수정 요청
   * @returns Promise<FilterDto> 수정된 필터 정보
   *
   * @example
   * ```typescript
   * const updatedFilter = await filterApiService.updateFilter('filter-uuid', {
   *   name: '수정된 필터 이름',
   *   isActive: false
   * })
   * ```
   */
  async updateFilter(filterId: string, request: UpdateFilterRequest): Promise<FilterDto> {
    return TypedApiClient.put<FilterDto, UpdateFilterRequest>(`/filters/${filterId}`, request)
  }

  /**
   * 필터를 삭제합니다.
   *
   * @param filterId 필터 ID
   * @returns Promise<void>
   *
   * @example
   * ```typescript
   * await filterApiService.deleteFilter('filter-uuid')
   * console.log('필터가 삭제되었습니다.')
   * ```
   */
  async deleteFilter(filterId: string): Promise<void> {
    return TypedApiClient.delete(`/filters/${filterId}`)
  }

  // ==================== 필터 우선순위 및 상태 관리 ====================

  /**
   * 필터의 우선순위를 변경합니다.
   *
   * @param updates 우선순위 변경 목록
   * @returns Promise<void>
   *
   * @example
   * ```typescript
   * await filterApiService.updateFilterPriority([
   *   { filterId: 'filter1', priority: 1 },
   *   { filterId: 'filter2', priority: 2 }
   * ])
   * ```
   */
  async updateFilterPriority(updates: FilterPriorityUpdate[]): Promise<void> {
    return TypedApiClient.put<void, FilterPriorityUpdate[]>('/filters/priority', updates)
  }

  /**
   * 여러 필터의 활성화 상태를 일괄 변경합니다.
   *
   * @param request 상태 변경 요청
   * @returns Promise<void>
   *
   * @example
   * ```typescript
   * // 선택된 필터들을 모두 비활성화
   * await filterApiService.updateFiltersStatus({
   *   filterIds: ['filter1', 'filter2', 'filter3'],
   *   isActive: false
   * })
   * ```
   */
  async updateFiltersStatus(request: BulkStatusUpdateRequest): Promise<void> {
    return TypedApiClient.put<void, BulkStatusUpdateRequest>('/filters/status', request)
  }

  // ==================== 필터 실행 및 테스트 ====================

  /**
   * 특정 메시지에 필터를 적용합니다 (수동 실행).
   *
   * @param messageId 메시지 ID
   * @returns Promise<string[]> 적용된 필터 ID 목록
   *
   * @example
   * ```typescript
   * const appliedFilters = await filterApiService.applyFiltersToMessage('message-uuid')
   * console.log(`${appliedFilters.length}개의 필터가 적용되었습니다.`)
   * ```
   */
  async applyFiltersToMessage(messageId: string): Promise<string[]> {
    return TypedApiClient.post<string[]>(`/filters/apply/${messageId}`, {})
  }

  /**
   * 필터를 테스트합니다.
   * 실제로 액션을 실행하지 않고 조건 일치 여부만 확인합니다.
   *
   * @param filterId 필터 ID
   * @param request 테스트 요청
   * @returns Promise<FilterTestResult> 테스트 결과
   *
   * @example
   * ```typescript
   * const result = await filterApiService.testFilter('filter-uuid', {
   *   testMessage: {
   *     subject: '테스트 제목',
   *     fromAddress: 'test@example.com',
   *     toAddresses: ['user@example.com'],
   *     bodyText: '테스트 내용',
   *     hasAttachments: false
   *   }
   * })
   * console.log('조건 일치:', result.matches)
   * ```
   */
  async testFilter(filterId: string, request: FilterTestRequest): Promise<FilterTestResult> {
    return TypedApiClient.post<FilterTestResult, FilterTestRequest>(
      `/filters/${filterId}/test`,
      request
    )
  }

  // ==================== 필터 복사 및 내보내기/가져오기 ====================

  /**
   * 기존 필터를 복사하여 새 필터를 생성합니다.
   *
   * @param filterId 복사할 필터 ID
   * @param name 새 필터 이름 (선택사항)
   * @returns Promise<FilterDto> 복사된 필터 정보
   *
   * @example
   * ```typescript
   * const copiedFilter = await filterApiService.copyFilter('filter-uuid', '복사된 필터')
   * console.log('필터가 복사되었습니다:', copiedFilter.name)
   * ```
   */
  async copyFilter(filterId: string, name?: string): Promise<FilterDto> {
    const payload = name ? { name } : {}
    return TypedApiClient.post<FilterDto>(`/filters/${filterId}/copy`, payload)
  }

  /**
   * 필터를 내보내기 형식으로 조회합니다.
   *
   * @param filterId 필터 ID
   * @returns Promise<FilterDto> 내보내기용 필터 정보
   */
  async exportFilter(filterId: string): Promise<FilterDto> {
    return TypedApiClient.get<FilterDto>(`/filters/${filterId}/export`)
  }

  /**
   * 필터를 가져옵니다.
   *
   * @param request 가져올 필터 정보
   * @returns Promise<FilterDto> 가져온 필터 정보
   */
  async importFilter(request: CreateFilterRequest): Promise<FilterDto> {
    return TypedApiClient.post<FilterDto, CreateFilterRequest>('/filters/import', request)
  }

  // ==================== 통계 ====================

  /**
   * 필터 사용 통계를 조회합니다.
   *
   * @returns Promise<FilterStatistics> 필터 통계 정보
   *
   * @example
   * ```typescript
   * const stats = await filterApiService.getFilterStatistics()
   * console.log(`활성 필터: ${stats.activeFilters}/${stats.totalFilters}`)
   * ```
   */
  async getFilterStatistics(): Promise<FilterStatistics> {
    return TypedApiClient.get<FilterStatistics>('/filters/statistics')
  }

  // ==================== 유틸리티 메서드 ====================

  /**
   * 필터를 JSON 파일로 다운로드합니다.
   *
   * @param filter 다운로드할 필터
   * @param filename 파일명 (선택사항)
   */
  downloadFilterAsJson(filter: FilterDto, filename?: string): void {
    const dataStr = JSON.stringify(filter, null, 2)
    const dataUri = `data:application/json;charset=utf-8,${encodeURIComponent(dataStr)}`

    const exportFileDefaultName = filename || `filter-${filter.name.replace(/\s+/g, '-')}.json`

    const linkElement = document.createElement('a')
    linkElement.setAttribute('href', dataUri)
    linkElement.setAttribute('download', exportFileDefaultName)
    linkElement.click()
  }

  /**
   * JSON 파일에서 필터를 읽어옵니다.
   *
   * @param file JSON 파일
   * @returns Promise<CreateFilterRequest> 필터 생성 요청 데이터
   */
  readFilterFromJson(file: File): Promise<CreateFilterRequest> {
    return new Promise((resolve, reject) => {
      const reader = new FileReader()
      reader.onload = (e) => {
        try {
          const json = JSON.parse(e.target?.result as string)
          resolve(json)
        } catch (_error) {
          reject(new Error(i18next.t('common:file.invalidJson')))
        }
      }
      reader.onerror = () => reject(new Error(i18next.t('common:file.readError')))
      reader.readAsText(file)
    })
  }

  /**
   * 필터 조건을 사람이 읽기 쉬운 형태로 포맷합니다.
   *
   * @param criteria 필터 조건
   * @returns string 포맷된 조건 문자열
   */
  formatCriteria(criteria: FilterCriteria): string {
    const fieldNames: Record<string, string> = {
      SUBJECT: i18next.t('common:filter.fields.subject'),
      FROM: i18next.t('common:filter.fields.from'),
      TO: i18next.t('common:filter.fields.to'),
      BODY: i18next.t('common:filter.fields.body'),
      HAS_ATTACHMENT: i18next.t('common:filter.fields.hasAttachment'),
    }

    const operatorNames: Record<string, string> = {
      CONTAINS: i18next.t('common:filter.operators.contains'),
      EQUALS: i18next.t('common:filter.operators.equals'),
      STARTS_WITH: i18next.t('common:filter.operators.startsWith'),
      ENDS_WITH: i18next.t('common:filter.operators.endsWith'),
      REGEX: i18next.t('common:filter.operators.regex'),
    }

    const fieldName = fieldNames[criteria.field] || criteria.field
    const operatorName = operatorNames[criteria.operator] || criteria.operator

    return `${fieldName} ${operatorName} "${criteria.value}"`
  }

  /**
   * 필터 액션을 사람이 읽기 쉬운 형태로 포맷합니다.
   *
   * @param actions 필터 액션 목록
   * @returns string[] 포맷된 액션 문자열 배열
   */
  formatActions(actions: FilterAction[]): string[] {
    const actionNames: Record<string, string> = {
      MOVE_TO_FOLDER: i18next.t('common:filter.actions.moveToFolder'),
      MARK_AS_READ: i18next.t('common:filter.actions.markAsRead'),
      MARK_AS_STARRED: i18next.t('common:filter.actions.markAsStarred'),
      DELETE: i18next.t('common:filter.actions.delete'),
      ADD_LABEL: i18next.t('common:filter.actions.addLabel'),
    }

    return actions.map((action) => {
      const actionName = actionNames[action.type] || action.type
      return action.value ? `${actionName}: ${action.value}` : actionName
    })
  }

  /**
   * 필터가 활성화되어 있는지 확인합니다.
   *
   * @param filter 필터 객체
   * @returns boolean 활성화 여부
   */
  isFilterActive(filter: FilterDto): boolean {
    return filter.isActive
  }
}

/**
 * 필터 API 서비스 인스턴스
 * 애플리케이션 전체에서 사용할 수 있는 싱글톤 인스턴스
 */
export const filterApiService = new FilterApiService()

/**
 * 기본 내보내기 (하위 호환성을 위해 유지)
 */
export default filterApiService

/**
 * 타입 내보내기 (중복 export 제거)
 */
