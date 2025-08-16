/**
 * 첨부파일 관련 API 클라이언트
 * Phase 1 MVP용 MinIO 파일 업로드 기능
 */

import { AxiosProgressEvent } from 'axios';
import { apiClient } from '../api';
import type { 
  FileUploadRequest, 
  FileUploadResponse, 
  Attachment 
} from '../../types/attachment';

/**
 * 파일 업로드 진행률 콜백 타입
 */
export type UploadProgressCallback = (progress: number) => void;

/**
 * 첨부파일 API 클라이언트
 */
export const attachmentApi = {
  /**
   * 파일 다운로드
   * @param attachmentId 첨부파일 ID
   * @returns 다운로드 성공 여부
   */
  downloadFile: async (attachmentId: string, filename: string): Promise<void> => {
    try {
      const response = await apiClient.get(`/attachments/${attachmentId}/download`, {
        responseType: 'blob', // 바이너리 데이터로 받기
        withCredentials: true, // 쿠키/인증 정보 포함
      });

      // Blob 생성 및 다운로드
      const blob = new Blob([response.data], { type: response.headers['content-type'] });
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = filename || 'download';
      document.body.appendChild(link);
      link.click();
      document.body.removeChild(link);
      window.URL.revokeObjectURL(url);
    } catch (error) {
      console.error('File download failed:', error);
      throw error;
    }
  },
  /**
   * 단일 파일 업로드
   * @param fileRequest 파일 업로드 요청
   * @param onProgress 업로드 진행률 콜백
   * @returns 업로드된 첨부파일 정보
   */
  uploadFile: async (
    fileRequest: FileUploadRequest,
    onProgress?: UploadProgressCallback
  ): Promise<FileUploadResponse> => {
    const formData = new FormData();
    formData.append('file', fileRequest.file);
    
    // 폴더 경로가 있으면 추가
    if (fileRequest.folder) {
      formData.append('folder', fileRequest.folder);
    }

    try {
      const response = await apiClient.post<any>('/attachments/upload', formData, {
        headers: {
          'Content-Type': 'multipart/form-data',
        },
        // 업로드 진행률 추적
        onUploadProgress: (progressEvent: AxiosProgressEvent) => {
          if (progressEvent.total && onProgress) {
            const percentCompleted = Math.round(
              (progressEvent.loaded * 100) / progressEvent.total
            );
            onProgress(percentCompleted);
          }
        },
      });

      // 백엔드 ApiResponse 구조 처리
      if (response.data && response.data.success) {
        return {
          success: true,
          message: response.data.message,
          attachment: response.data.data // ApiResponse의 data 필드에 실제 첨부파일 정보가 있음
        };
      } else {
        return {
          success: false,
          message: response.data?.message || '파일 업로드에 실패했습니다.',
        };
      }
    } catch (error: any) {
      // 에러 처리 및 사용자 친화적 메시지 반환
      const errorMessage = error.response?.data?.message || 
                          error.message || 
                          '파일 업로드 중 오류가 발생했습니다.';
      
      return {
        success: false,
        message: errorMessage,
      };
    }
  },

  /**
   * 여러 파일 동시 업로드
   * @param files 업로드할 파일 목록
   * @param folder 업로드할 폴더 (선택사항)
   * @param onProgress 각 파일의 진행률 콜백 (파일 인덱스와 진행률)
   * @returns 업로드 결과 목록
   */
  uploadMultipleFiles: async (
    files: File[],
    folder?: string,
    onProgress?: (fileIndex: number, progress: number) => void
  ): Promise<FileUploadResponse[]> => {
    const uploadPromises = files.map((file, index) => {
      const fileRequest: FileUploadRequest = { file, folder };
      const progressCallback = onProgress 
        ? (progress: number) => onProgress(index, progress)
        : undefined;
      
      return attachmentApi.uploadFile(fileRequest, progressCallback);
    });

    // 모든 파일 업로드를 병렬로 처리
    return Promise.all(uploadPromises);
  },

  /**
   * 메시지에 첨부된 파일 목록 조회
   * @param messageId 메시지 ID
   * @returns 첨부파일 목록
   */
  getAttachmentsByMessage: async (messageId: string): Promise<Attachment[]> => {
    try {
      const response = await apiClient.get<Attachment[]>(`/attachments/message/${messageId}`);
      return response.data;
    } catch (error) {
      console.error('첨부파일 목록 조회 실패:', error);
      return [];
    }
  },

  /**
   * 첨부파일 다운로드
   * @param attachmentId 첨부파일 ID
   * @returns Blob 데이터
   */
  downloadAttachment: async (attachmentId: string): Promise<Blob> => {
    const response = await apiClient.get(`/attachments/download/${attachmentId}`, {
      responseType: 'blob',
    });
    return response.data;
  },

  /**
   * 첨부파일 다운로드 URL 생성 (임시 URL)
   * @param attachmentId 첨부파일 ID
   * @returns 다운로드 URL
   */
  getDownloadUrl: async (attachmentId: string): Promise<string> => {
    const response = await apiClient.get<{ downloadUrl: string }>(`/attachments/${attachmentId}/download-url`);
    return response.data.downloadUrl;
  },

  /**
   * 첨부파일 삭제
   * @param attachmentId 첨부파일 ID
   * @returns 삭제 성공 여부
   */
  deleteAttachment: async (attachmentId: string): Promise<boolean> => {
    try {
      await apiClient.delete(`/attachments/${attachmentId}`);
      return true;
    } catch (error) {
      console.error('첨부파일 삭제 실패:', error);
      return false;
    }
  },

  /**
   * 첨부파일 상세 정보 조회
   * @param attachmentId 첨부파일 ID
   * @returns 첨부파일 정보
   */
  getAttachmentInfo: async (attachmentId: string): Promise<Attachment | null> => {
    try {
      const response = await apiClient.get<Attachment>(`/attachments/${attachmentId}`);
      return response.data;
    } catch (error) {
      console.error('첨부파일 정보 조회 실패:', error);
      return null;
    }
  },

  /**
   * 사용자의 모든 첨부파일 목록 조회 (페이징)
   * @param params 페이징 및 정렬 파라미터
   * @returns 첨부파일 목록과 페이징 정보
   */
  getUserAttachments: async (params?: {
    page?: number;
    size?: number;
    sortBy?: string;
    sortDir?: 'asc' | 'desc';
  }) => {
    const response = await apiClient.get('/attachments', { params });
    return response.data;
  },

  /**
   * 첨부파일 검색
   * @param keyword 검색 키워드
   * @param params 추가 파라미터
   * @returns 검색된 첨부파일 목록
   */
  searchAttachments: async (
    keyword: string,
    params?: {
      page?: number;
      size?: number;
      mimeType?: string;
    }
  ) => {
    const response = await apiClient.get('/attachments/search', {
      params: { keyword, ...params }
    });
    return response.data;
  },
};

/**
 * 파일 업로드 유틸리티 함수들
 */
export const fileUploadUtils = {
  /**
   * 파일 크기 검증
   * @param file 파일 객체
   * @param maxSize 최대 크기 (바이트)
   * @returns 유효성 검사 결과
   */
  validateFileSize: (file: File, maxSize: number = 10 * 1024 * 1024): boolean => {
    return file.size <= maxSize;
  },

  /**
   * 파일 타입 검증
   * @param file 파일 객체
   * @param allowedTypes 허용할 MIME 타입 패턴 배열
   * @returns 유효성 검사 결과
   */
  validateFileType: (file: File, allowedTypes?: string[]): boolean => {
    if (!allowedTypes || allowedTypes.length === 0) {
      return true; // 제한이 없으면 모든 타입 허용
    }
    
    return allowedTypes.some(pattern => {
      if (pattern.includes('*')) {
        // 와일드카드 패턴 처리 (예: image/*)
        const [type] = pattern.split('/');
        return file.type.startsWith(type + '/');
      }
      return file.type === pattern;
    });
  },

  /**
   * 중복 파일명 처리
   * @param filename 원본 파일명
   * @param existingFiles 기존 파일 목록
   * @returns 중복되지 않는 파일명
   */
  generateUniqueFilename: (filename: string, existingFiles: string[]): string => {
    if (!existingFiles.includes(filename)) {
      return filename;
    }

    const dotIndex = filename.lastIndexOf('.');
    const name = dotIndex > 0 ? filename.substring(0, dotIndex) : filename;
    const extension = dotIndex > 0 ? filename.substring(dotIndex) : '';

    let counter = 1;
    let newFilename = `${name}_${counter}${extension}`;

    while (existingFiles.includes(newFilename)) {
      counter++;
      newFilename = `${name}_${counter}${extension}`;
    }

    return newFilename;
  },

  /**
   * 파일 미리보기 URL 생성 (이미지 파일용)
   * @param file 파일 객체
   * @returns 미리보기 URL (이미지가 아니면 null)
   */
  createPreviewUrl: (file: File): string | null => {
    if (!file.type.startsWith('image/')) {
      return null;
    }
    return URL.createObjectURL(file);
  },
};