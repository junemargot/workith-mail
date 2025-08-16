/**
 * 필터 관련 타입 정의
 */

export interface FilterConditionType {
  value: string;
  label: string;
}

export interface FilterOperator {
  value: string;
  label: string;
}

export interface FilterActionType {
  value: string;
  label: string;
}

export interface FilterMetadata {
  conditionTypes: FilterConditionType[];
  operators: FilterOperator[];
  actionTypes: FilterActionType[];
}

export interface FilterCondition {
  id?: string;
  conditionType: string;
  operator: string;
  value?: string;
  caseSensitive?: boolean;
  isRegex?: boolean;
}

export interface FilterAction {
  id?: string;
  actionType: string;
  actionValue?: string;
  sortOrder?: number;
}

export interface FilterStats {
  executionCount: number;
  averageExecutionTime?: number;
  lastExecuted?: string;
  messagesProcessed: number;
}

export interface Filter {
  id: string;
  name: string;
  description?: string;
  isActive: boolean;
  priority: number;
  applyToExisting?: boolean;
  createdAt: string;
  updatedAt?: string;
  conditions: FilterCondition[];
  actions: FilterAction[];
  stats?: FilterStats;
}

export interface FilterSummary {
  id: string;
  name: string;
  description?: string;
  isActive: boolean;
  priority: number;
  conditionCount: number;
  actionCount: number;
  createdAt: string;
  stats?: FilterStats;
}

export interface CreateFilterRequest {
  name: string;
  description?: string;
  isActive?: boolean;
  priority?: number;
  applyToExisting?: boolean;
  conditions: Omit<FilterCondition, 'id'>[];
  actions: Omit<FilterAction, 'id'>[];
}

export interface UpdateFilterRequest {
  name: string;
  description?: string;
  isActive?: boolean;
  applyToExisting?: boolean;
  conditions?: Omit<FilterCondition, 'id'>[];
  actions?: Omit<FilterAction, 'id'>[];
}

export interface FilterPriorityUpdate {
  filterId: string;
  newPriority: number;
}

export interface FilterTestRequest {
  messageId: string;
}

export interface FilterTestResult {
  messageId: string;
  matched: boolean;
  matchedConditions: string[];
  appliedActions: string[];
  reason: string;
}

export interface BulkStatusUpdateRequest {
  filterIds: string[];
  isActive: boolean;
}

export interface FilterExecutionLog {
  id: string;
  filterId: string;
  filterName: string;
  messageId: string;
  messageSubject: string;
  executedAt: string;
  actionsApplied: string[];
  executionTimeMs: number;
}

export interface FilterSearchRequest {
  name?: string;
  isActive?: boolean;
  conditionType?: string;
  actionType?: string;
  sortBy?: string;
  sortDirection?: string;
  page?: number;
  size?: number;
}

export interface FilterStatistics {
  totalFilters: number;
  activeFilters: number;
  inactiveFilters: number;
  totalExecutions: number;
  topFilters: FilterSummary[];
}

// 조건 빌더에서 사용할 조건 그룹
export interface ConditionGroup {
  id: string;
  operator: 'AND' | 'OR';
  conditions: (FilterCondition | ConditionGroup)[];
}

// 필터 생성/수정 폼 데이터
export interface FilterFormData {
  name: string;
  description: string;
  isActive: boolean;
  applyToExisting: boolean;
  conditions: FilterCondition[];
  actions: FilterAction[];
}

// 드래그 앤 드롭을 위한 필터 아이템
export interface DraggableFilter extends FilterSummary {
  isDragging?: boolean;
}

// API 응답 타입들
export interface ApiResponse<T> {
  success: boolean;
  data: T;
  message?: string;
  error?: string;
}

export interface PaginatedResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
}