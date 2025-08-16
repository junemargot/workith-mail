import { apiClient } from './api';

// 타입 정의
export interface TemplateCategory {
  id: string;
  name: string;
  description?: string;
  color?: string;
  createdBy: string;
  creatorName?: string;
  templateCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface MailTemplate {
  id: string;
  name: string;
  subject?: string;
  content: string;
  categoryId?: string;
  categoryName?: string;
  categoryColor?: string;
  variables?: string; // JSON 문자열
  isShared: boolean;
  sharedWithOrganization: boolean;
  usageCount: number;
  createdBy: string;
  creatorName?: string;
  createdAt: string;
  updatedAt: string;
}

export interface CreateCategoryRequest {
  name: string;
  description?: string;
  color?: string;
}

export interface CreateTemplateRequest {
  name: string;
  subject?: string;
  content: string;
  categoryId?: string;
  variables?: string;
  isShared?: boolean;
  sharedWithOrganization?: boolean;
}

export interface UseTemplateRequest {
  templateId: string;
  variableValues: Record<string, any>;
}

export interface UseTemplateResponse {
  subject: string;
  content: string;
  templateId: string;
  templateName: string;
}

// ============= 카테고리 관리 API =============

/**
 * 템플릿 카테고리 목록 조회
 */
export const getTemplateCategories = async (): Promise<TemplateCategory[]> => {
  const response = await apiClient.get('/templates/categories');
  return response.data.data || response.data || [];
};

/**
 * 템플릿 카테고리 생성
 */
export const createTemplateCategory = async (data: CreateCategoryRequest): Promise<TemplateCategory> => {
  const response = await apiClient.post('/templates/categories', data);
  return response.data.data || response.data;
};

/**
 * 템플릿 카테고리 수정
 */
export const updateTemplateCategory = async (
  categoryId: string, 
  data: CreateCategoryRequest
): Promise<TemplateCategory> => {
  const response = await apiClient.put(`/templates/categories/${categoryId}`, data);
  return response.data.data || response.data;
};

/**
 * 템플릿 카테고리 삭제
 */
export const deleteTemplateCategory = async (categoryId: string): Promise<void> => {
  await apiClient.delete(`/templates/categories/${categoryId}`);
};

// ============= 템플릿 관리 API =============

/**
 * 템플릿 목록 조회 (페이징)
 */
export const getTemplates = async (page: number = 0, size: number = 20): Promise<{
  content: MailTemplate[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
}> => {
  const response = await apiClient.get('/templates', {
    params: { page, size }
  });
  return response.data.data || response.data;
};

/**
 * 카테고리별 템플릿 목록 조회
 */
export const getTemplatesByCategory = async (categoryId: string): Promise<MailTemplate[]> => {
  const response = await apiClient.get(`/templates/categories/${categoryId}/templates`);
  return response.data.data || response.data || [];
};

/**
 * 인기 템플릿 조회
 */
export const getPopularTemplates = async (limit: number = 10): Promise<MailTemplate[]> => {
  const response = await apiClient.get('/templates/popular', {
    params: { limit }
  });
  return response.data.data || response.data || [];
};

/**
 * 템플릿 검색
 */
export const searchTemplates = async (keyword: string): Promise<MailTemplate[]> => {
  const response = await apiClient.get('/templates/search', {
    params: { keyword }
  });
  return response.data.data || response.data || [];
};

/**
 * 템플릿 상세 조회
 */
export const getTemplate = async (templateId: string): Promise<MailTemplate> => {
  const response = await apiClient.get(`/templates/${templateId}`);
  return response.data.data || response.data;
};

/**
 * 템플릿 생성
 */
export const createTemplate = async (data: CreateTemplateRequest): Promise<MailTemplate> => {
  const response = await apiClient.post('/templates', data);
  return response.data.data || response.data;
};

/**
 * 템플릿 수정
 */
export const updateTemplate = async (
  templateId: string, 
  data: CreateTemplateRequest
): Promise<MailTemplate> => {
  const response = await apiClient.put(`/templates/${templateId}`, data);
  return response.data.data || response.data;
};

/**
 * 템플릿 삭제
 */
export const deleteTemplate = async (templateId: string): Promise<void> => {
  await apiClient.delete(`/templates/${templateId}`);
};

/**
 * 템플릿 사용 (변수 치환)
 */
export const useTemplate = async (data: UseTemplateRequest): Promise<UseTemplateResponse> => {
  const response = await apiClient.post('/templates/use', data);
  return response.data.data || response.data;
};