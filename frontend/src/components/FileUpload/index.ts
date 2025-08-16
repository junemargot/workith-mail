/**
 * FileUpload 컴포넌트 모듈 export
 * Phase 1 MVP용 파일 업로드 컴포넌트들을 한 곳에서 내보내기
 */

export type { UploadProgressCallback } from '../../services/api/attachmentApi'
// API 관련 (re-export)
export { attachmentApi, fileUploadUtils } from '../../services/api/attachmentApi'
// 타입 정의들 (re-export)
export type {
  Attachment,
  FileItemProps,
  FileUploadItem,
  FileUploadProps,
  FileUploadRequest,
  FileUploadResponse,
  UploadStatus,
} from '../../types/attachment'
// 유틸리티 함수들 (re-export)
export {
  formatFileSize,
  getFileIconType,
} from '../../types/attachment'
// 개별 컴포넌트들
export { default as FileItemComponent, FileItem, FileList } from './FileItem'
// 메인 컴포넌트
export { default as FileUpload, FileUpload as FileUploadComponent } from './FileUpload'
