/**
 * 첨부파일 관련 타입 정의
 * Phase 1 MVP용 첨부파일 타입들
 */

/**
 * 파일 업로드 상태
 */
export type UploadStatus = 'pending' | 'uploading' | 'success' | 'error'

/**
 * 업로드할 파일의 정보
 */
export interface FileUploadItem {
  /** 고유 식별자 (UUIDv7) */
  id: string
  /** 파일 객체 */
  file: File
  /** 업로드 상태 */
  status: UploadStatus
  /** 업로드 진행률 (0-100) */
  progress: number
  /** 에러 메시지 (업로드 실패 시) */
  error?: string
  /** 업로드 완료 후 서버에서 반환받은 첨부파일 정보 */
  attachment?: Attachment
}

/**
 * 서버에 저장된 첨부파일 정보
 */
export interface Attachment {
  /** 첨부파일 고유 식별자 */
  id: string
  /** 표시용 파일명 */
  displayName: string
  /** 파일 콘텐츠 타입 */
  contentType: string
  /** 형식화된 파일 크기 */
  formattedSize: string
  /** 다운로드 URL */
  downloadUrl?: string
  /** 파일 타입 분류 (image, document, pdf 등) */
  fileType?: string
  /** 생성일시 */
  createdAt?: string
  /** 인라인 표시 여부 */
  isInline?: boolean
}

/**
 * 파일 업로드 요청 DTO
 */
export interface FileUploadRequest {
  /** 파일 객체 */
  file: File
  /** 업로드할 폴더 경로 (선택사항) */
  folder?: string
}

/**
 * 파일 업로드 응답 DTO
 */
export interface FileUploadResponse {
  /** 업로드 성공 여부 */
  success: boolean
  /** 업로드된 첨부파일 정보 */
  attachment?: Attachment
  /** 에러 메시지 */
  message?: string
}

/**
 * 파일 업로드 컴포넌트 Props
 */
export interface FileUploadProps {
  /** 업로드 완료 콜백 */
  onUploadComplete?: (attachments: Attachment[]) => void
  /** 단일 파일 업로드 성공 콜백 */
  onUploadSuccess?: (attachment: Attachment) => void
  /** 업로드 에러 콜백 */
  onUploadError?: (error: string) => void
  /** 최대 파일 수 (기본값: 5) */
  maxFiles?: number
  /** 최대 파일 크기 바이트 (기본값: 10MB) */
  maxFileSize?: number
  /** 허용할 파일 타입 MIME 패턴 */
  acceptedFileTypes?: string[]
  /** 비활성화 여부 */
  disabled?: boolean
  /** CSS 클래스명 */
  className?: string
  /** 메시지 ID (업로드된 파일을 연결할 메시지) */
  messageId?: string
  /** 완료된 첨부파일 목록 */
  completedAttachments?: Attachment[]
  /** 완료된 첨부파일 제거 콜백 */
  onRemoveAttachment?: (attachmentId: string) => void
}

/**
 * 파일 아이템 컴포넌트 Props
 */
export interface FileItemProps {
  /** 파일 업로드 아이템 */
  item: FileUploadItem
  /** 파일 삭제 콜백 */
  onRemove: (id: string) => void
  /** 재시도 콜백 */
  onRetry?: (id: string) => void
}

/**
 * 파일 크기를 사람이 읽기 쉬운 형태로 변환
 */
export const formatFileSize = (bytes: number): string => {
  if (bytes === 0) return '0 Bytes'

  const k = 1024
  const sizes = ['Bytes', 'KB', 'MB', 'GB']
  const i = Math.floor(Math.log(bytes) / Math.log(k))

  return `${parseFloat((bytes / k ** i).toFixed(2))} ${sizes[i]}`
}

/**
 * 파일 확장자로부터 아이콘 타입 결정
 */
export const getFileIconType = (filename: string): string => {
  const extension = filename.split('.').pop()?.toLowerCase()

  switch (extension) {
    case 'pdf':
      return 'pdf'
    case 'doc':
    case 'docx':
      return 'document'
    case 'xls':
    case 'xlsx':
      return 'spreadsheet'
    case 'ppt':
    case 'pptx':
      return 'presentation'
    case 'jpg':
    case 'jpeg':
    case 'png':
    case 'gif':
    case 'bmp':
    case 'webp':
      return 'image'
    case 'zip':
    case 'rar':
    case '7z':
    case 'tar':
    case 'gz':
      return 'archive'
    case 'txt':
    case 'md':
      return 'text'
    default:
      return 'file'
  }
}
