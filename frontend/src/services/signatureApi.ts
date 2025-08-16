import { apiClient } from './api';

// 타입 정의
export interface MailSignature {
  id: string;
  name: string;
  content: string;
  plainTextContent?: string;
  isDefault: boolean;
  signatureType: 'PERSONAL' | 'BUSINESS';
  signatureTypeDescription: string;
  includeImage: boolean;
  imageUrl?: string;
  createdBy: string;
  creatorName?: string;
  createdAt: string;
  updatedAt: string;
}

export interface CreateSignatureRequest {
  name: string;
  content: string;
  plainTextContent?: string;
  isDefault?: boolean;
  signatureType?: 'PERSONAL' | 'BUSINESS';
  includeImage?: boolean;
  imageUrl?: string;
}

// ============= 서명 관리 API =============

/**
 * 서명 목록 조회
 */
export const getSignatures = async (): Promise<MailSignature[]> => {
  const response = await apiClient.get('/signatures');
  return response.data.data || response.data || [];
};

/**
 * 타입별 서명 목록 조회
 */
export const getSignaturesByType = async (signatureType: 'PERSONAL' | 'BUSINESS'): Promise<MailSignature[]> => {
  const response = await apiClient.get(`/signatures/type/${signatureType}`);
  return response.data.data || response.data || [];
};

/**
 * 기본 서명 조회
 */
export const getDefaultSignature = async (): Promise<MailSignature | null> => {
  try {
    const response = await apiClient.get('/signatures/default');
    return response.data.data || response.data || null;
  } catch (error: any) {
    if (error.response?.status === 404) {
      return null;
    }
    throw error;
  }
};

/**
 * 서명 상세 조회
 */
export const getSignature = async (signatureId: string): Promise<MailSignature> => {
  const response = await apiClient.get(`/signatures/${signatureId}`);
  return response.data.data || response.data;
};

/**
 * 서명 생성
 */
export const createSignature = async (data: CreateSignatureRequest): Promise<MailSignature> => {
  const response = await apiClient.post('/signatures', data);
  return response.data.data || response.data;
};

/**
 * 서명 수정
 */
export const updateSignature = async (
  signatureId: string, 
  data: CreateSignatureRequest
): Promise<MailSignature> => {
  const response = await apiClient.put(`/signatures/${signatureId}`, data);
  return response.data.data || response.data;
};

/**
 * 서명 삭제
 */
export const deleteSignature = async (signatureId: string): Promise<void> => {
  await apiClient.delete(`/signatures/${signatureId}`);
};

/**
 * 기본 서명 설정
 */
export const setDefaultSignature = async (signatureId: string): Promise<void> => {
  await apiClient.post(`/signatures/${signatureId}/set-default`);
};

/**
 * 서명 복제
 */
export const duplicateSignature = async (signatureId: string): Promise<MailSignature> => {
  const response = await apiClient.post(`/signatures/${signatureId}/duplicate`);
  return response.data.data || response.data;
};