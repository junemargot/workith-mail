/**
 * 공통 에러 핸들링 유틸리티
 * 모든 store에서 사용하는 타입 안전한 에러 처리
 */

import { AxiosError } from 'axios';
import toast from 'react-hot-toast';

/**
 * API 에러 응답 타입
 */
export interface ApiErrorResponse {
  message?: string;
  error?: string;
  statusCode?: number;
  timestamp?: string;
  path?: string;
  details?: Record<string, unknown>;
}

/**
 * 처리된 에러 타입
 */
export interface ProcessedError {
  message: string;
  code?: string;
  statusCode?: number;
  details?: Record<string, unknown>;
}

/**
 * 에러 타입 가드 - AxiosError인지 확인
 */
export function isAxiosError(error: unknown): error is AxiosError<ApiErrorResponse> {
  return (
    typeof error === 'object' &&
    error !== null &&
    'isAxiosError' in error &&
    (error as AxiosError).isAxiosError === true
  );
}

/**
 * 에러 타입 가드 - Error 객체인지 확인
 */
export function isError(error: unknown): error is Error {
  return (
    typeof error === 'object' &&
    error !== null &&
    'message' in error &&
    typeof (error as Error).message === 'string'
  );
}

/**
 * 에러 메시지 추출
 * unknown 타입의 에러에서 안전하게 메시지를 추출
 */
export function extractErrorMessage(error: unknown): string {
  // AxiosError 처리
  if (isAxiosError(error)) {
    const responseData = error.response?.data;
    
    // API 응답 메시지 우선 사용
    if (responseData?.message) {
      return responseData.message;
    }
    if (responseData?.error) {
      return responseData.error;
    }
    
    // HTTP 상태 코드별 기본 메시지
    if (error.response?.status) {
      return getHttpErrorMessage(error.response.status);
    }
    
    // 네트워크 에러
    if (error.code === 'ECONNABORTED') {
      return '요청 시간이 초과되었습니다.';
    }
    if (error.code === 'ERR_NETWORK') {
      return '네트워크 연결을 확인해주세요.';
    }
  }
  
  // 일반 Error 객체
  if (isError(error)) {
    return error.message;
  }
  
  // 문자열 에러
  if (typeof error === 'string') {
    return error;
  }
  
  // 알 수 없는 에러
  return '알 수 없는 오류가 발생했습니다.';
}

/**
 * HTTP 상태 코드별 에러 메시지
 */
function getHttpErrorMessage(statusCode: number): string {
  const messages: Record<number, string> = {
    400: '잘못된 요청입니다.',
    401: '인증이 필요합니다. 다시 로그인해주세요.',
    403: '접근 권한이 없습니다.',
    404: '요청한 리소스를 찾을 수 없습니다.',
    408: '요청 시간이 초과되었습니다.',
    409: '요청이 현재 서버 상태와 충돌합니다.',
    422: '요청을 처리할 수 없습니다.',
    429: '너무 많은 요청을 보냈습니다. 잠시 후 다시 시도해주세요.',
    500: '서버 오류가 발생했습니다.',
    502: '게이트웨이 오류가 발생했습니다.',
    503: '서비스를 일시적으로 사용할 수 없습니다.',
    504: '게이트웨이 시간이 초과되었습니다.',
  };
  
  return messages[statusCode] || `오류가 발생했습니다. (코드: ${statusCode})`;
}

/**
 * 에러를 ProcessedError 형태로 변환
 */
export function processError(error: unknown): ProcessedError {
  const message = extractErrorMessage(error);
  
  if (isAxiosError(error)) {
    return {
      message,
      code: error.code,
      statusCode: error.response?.status,
      details: error.response?.data?.details,
    };
  }
  
  if (isError(error)) {
    return {
      message,
      code: error.name,
    };
  }
  
  return { message };
}

/**
 * 에러 로깅
 * 개발 환경에서만 콘솔에 상세 정보 출력
 */
export function logError(error: unknown, context?: string): void {
  // @ts-ignore - Vite의 import.meta.env 타입 정의 임시 무시
  if (import.meta.env?.DEV !== false) {
    console.group(`🔴 Error${context ? ` in ${context}` : ''}`);
    
    if (isAxiosError(error)) {
      console.error('Type: AxiosError');
      console.error('Status:', error.response?.status);
      console.error('Data:', error.response?.data);
      console.error('Config:', {
        url: error.config?.url,
        method: error.config?.method,
        headers: error.config?.headers,
      });
    } else if (isError(error)) {
      console.error('Type: Error');
      console.error('Name:', error.name);
      console.error('Message:', error.message);
      console.error('Stack:', error.stack);
    } else {
      console.error('Type: Unknown');
      console.error('Value:', error);
    }
    
    console.groupEnd();
  }
}

/**
 * 토스트 에러 표시
 * 사용자에게 에러 메시지를 토스트로 표시
 */
export function showErrorToast(error: unknown, customMessage?: string): void {
  const message = customMessage || extractErrorMessage(error);
  toast.error(message, {
    duration: 4000,
    position: 'top-right',
  });
}

/**
 * 에러 핸들링 래퍼
 * async 함수를 감싸서 에러를 자동으로 처리
 */
export async function handleAsyncError<T>(
  asyncFn: () => Promise<T>,
  options?: {
    context?: string;
    showToast?: boolean;
    customMessage?: string;
    onError?: (error: ProcessedError) => void;
  }
): Promise<T | undefined> {
  try {
    return await asyncFn();
  } catch (error) {
    const processedError = processError(error);
    
    // 에러 로깅
    logError(error, options?.context);
    
    // 토스트 표시
    if (options?.showToast !== false) {
      showErrorToast(error, options?.customMessage);
    }
    
    // 커스텀 에러 핸들러 실행
    if (options?.onError) {
      options.onError(processedError);
    }
    
    return undefined;
  }
}

/**
 * 재시도 로직이 포함된 에러 핸들링
 */
export async function handleWithRetry<T>(
  asyncFn: () => Promise<T>,
  options?: {
    maxRetries?: number;
    retryDelay?: number;
    shouldRetry?: (error: unknown, attempt: number) => boolean;
    onRetry?: (attempt: number) => void;
  }
): Promise<T> {
  const maxRetries = options?.maxRetries ?? 3;
  const retryDelay = options?.retryDelay ?? 1000;
  
  let lastError: unknown;
  
  for (let attempt = 1; attempt <= maxRetries; attempt++) {
    try {
      return await asyncFn();
    } catch (error) {
      lastError = error;
      
      // 재시도 여부 결정
      const shouldRetry = options?.shouldRetry?.(error, attempt) ?? 
        (isAxiosError(error) && error.response?.status ? error.response.status >= 500 : false);
      
      if (attempt < maxRetries && shouldRetry) {
        options?.onRetry?.(attempt);
        await new Promise(resolve => setTimeout(resolve, retryDelay * attempt));
      } else {
        break;
      }
    }
  }
  
  throw lastError;
}

/**
 * 폼 유효성 검사 에러 처리
 */
export interface ValidationError {
  field: string;
  message: string;
}

export function extractValidationErrors(error: unknown): ValidationError[] {
  if (!isAxiosError(error) || error.response?.status !== 422) {
    return [];
  }
  
  const details = error.response.data?.details;
  if (!details || typeof details !== 'object') {
    return [];
  }
  
  return Object.entries(details).map(([field, message]) => ({
    field,
    message: typeof message === 'string' ? message : '유효하지 않은 값입니다.',
  }));
}