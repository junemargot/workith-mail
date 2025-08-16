/**
 * FileUpload 컴포넌트 모듈 export
 * Phase 1 MVP용 파일 업로드 컴포넌트들을 한 곳에서 내보내기
 */

// 메인 컴포넌트
export { default as FileUpload } from './FileUpload';
export { FileUpload as FileUploadComponent } from './FileUpload';

// 개별 컴포넌트들
export { FileItem, FileList } from './FileItem';
export { default as FileItemComponent } from './FileItem';

// 타입 정의들 (re-export)
export type {
  FileUploadProps,
  FileItemProps,
  FileUploadItem,
  UploadStatus,
  Attachment,
  FileUploadRequest,
  FileUploadResponse,
} from '../../types/attachment';

// API 관련 (re-export)
export { attachmentApi, fileUploadUtils } from '../../services/api/attachmentApi';
export type { UploadProgressCallback } from '../../services/api/attachmentApi';

// 유틸리티 함수들 (re-export)
export {
  formatFileSize,
  getFileIconType,
} from '../../types/attachment';