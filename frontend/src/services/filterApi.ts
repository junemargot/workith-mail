import { apiClient } from './api';
import {
  FilterMetadata,
  FilterSummary,
  Filter,
  CreateFilterRequest,
  UpdateFilterRequest,
  FilterPriorityUpdate,
  FilterTestRequest,
  FilterTestResult,
  BulkStatusUpdateRequest,
  FilterStatistics,
  ApiResponse
} from '../types/filter';

class FilterApiService {
  /**
   * 필터 메타데이터 조회 (조건 타입, 연산자, 액션 타입)
   */
  async getFilterMetadata(): Promise<FilterMetadata> {
    const response = await apiClient.get<ApiResponse<FilterMetadata>>(
      '/filters/metadata'
    );
    return response.data.data;
  }

  /**
   * 사용자의 모든 필터 조회
   */
  async getUserFilters(): Promise<FilterSummary[]> {
    const response = await apiClient.get<ApiResponse<FilterSummary[]>>(
      '/filters'
    );
    return response.data.data;
  }

  /**
   * 필터 상세 조회
   */
  async getFilter(filterId: string): Promise<Filter> {
    const response = await apiClient.get<ApiResponse<Filter>>(
      `/filters/${filterId}`
    );
    return response.data.data;
  }

  /**
   * 필터 생성
   */
  async createFilter(request: CreateFilterRequest): Promise<Filter> {
    const response = await apiClient.post<ApiResponse<Filter>>(
      '/filters',
      request
    );
    return response.data.data;
  }

  /**
   * 필터 수정
   */
  async updateFilter(filterId: string, request: UpdateFilterRequest): Promise<Filter> {
    const response = await apiClient.put<ApiResponse<Filter>>(
      `/filters/${filterId}`,
      request
    );
    return response.data.data;
  }

  /**
   * 필터 삭제
   */
  async deleteFilter(filterId: string): Promise<void> {
    await apiClient.delete<ApiResponse<void>>(
      `/filters/${filterId}`
    );
  }

  /**
   * 필터 우선순위 변경
   */
  async updateFilterPriority(requests: FilterPriorityUpdate[]): Promise<void> {
    await apiClient.put<ApiResponse<void>>(
      '/filters/priority',
      requests
    );
  }

  /**
   * 필터 활성화/비활성화 일괄 처리
   */
  async updateFiltersStatus(request: BulkStatusUpdateRequest): Promise<void> {
    await apiClient.put<ApiResponse<void>>(
      '/filters/status',
      request
    );
  }

  /**
   * 특정 메시지에 필터 적용 (수동 실행)
   */
  async applyFiltersToMessage(messageId: string): Promise<string[]> {
    const response = await apiClient.post<ApiResponse<string[]>>(
      `/filters/apply/${messageId}`,
      {}
    );
    return response.data.data;
  }

  /**
   * 필터 테스트
   */
  async testFilter(filterId: string, request: FilterTestRequest): Promise<FilterTestResult> {
    const response = await apiClient.post<ApiResponse<FilterTestResult>>(
      `/filters/${filterId}/test`,
      request
    );
    return response.data.data;
  }

  /**
   * 필터 복사
   */
  async copyFilter(filterId: string, name?: string): Promise<Filter> {
    const payload = name ? { name } : {};
    const response = await apiClient.post<ApiResponse<Filter>>(
      `/filters/${filterId}/copy`,
      payload
    );
    return response.data.data;
  }

  /**
   * 필터 내보내기
   */
  async exportFilter(filterId: string): Promise<Filter> {
    const response = await apiClient.get<ApiResponse<Filter>>(
      `/filters/${filterId}/export`
    );
    return response.data.data;
  }

  /**
   * 필터 가져오기
   */
  async importFilter(request: CreateFilterRequest): Promise<Filter> {
    const response = await apiClient.post<ApiResponse<Filter>>(
      '/filters/import',
      request
    );
    return response.data.data;
  }

  /**
   * 필터 사용 통계 조회
   */
  async getFilterStatistics(): Promise<FilterStatistics> {
    const response = await apiClient.get<ApiResponse<FilterStatistics>>(
      '/filters/statistics'
    );
    return response.data.data;
  }

  /**
   * 필터를 JSON으로 다운로드
   */
  downloadFilterAsJson(filter: Filter, filename?: string) {
    const dataStr = JSON.stringify(filter, null, 2);
    const dataUri = 'data:application/json;charset=utf-8,'+ encodeURIComponent(dataStr);
    
    const exportFileDefaultName = filename || `filter-${filter.name.replace(/\s+/g, '-')}.json`;
    
    const linkElement = document.createElement('a');
    linkElement.setAttribute('href', dataUri);
    linkElement.setAttribute('download', exportFileDefaultName);
    linkElement.click();
  }

  /**
   * JSON 파일에서 필터 읽기
   */
  readFilterFromJson(file: File): Promise<CreateFilterRequest> {
    return new Promise((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = (e) => {
        try {
          const json = JSON.parse(e.target?.result as string);
          resolve(json);
        } catch (error) {
          reject(new Error('Invalid JSON file'));
        }
      };
      reader.onerror = () => reject(new Error('Failed to read file'));
      reader.readAsText(file);
    });
  }
}

export const filterApi = new FilterApiService();