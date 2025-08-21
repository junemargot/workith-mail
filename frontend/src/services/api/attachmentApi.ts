/**
 * 타입 안전성이 보장된 첨부파일 API 서비스
 *
 * OpenAPI 스펙에서 자동 생성된 타입들을 사용하여
 * 완전한 타입 안전성을 제공하는 첨부파일 관련 API 클라이언트입니다.
 *
 * 지원하는 기능:
 * - 단일/다중 파일 업로드 (MinIO 기반)
 * - 파일 다운로드 및 자동 다운로드
 * - 첨부파일 메타데이터 관리
 * - 업로드 진행률 추적
 * - 파일 유효성 검증
 * - 파일 검색 및 관리
 */

import type { AxiosProgressEvent } from 'axios'
import type { PageRequest, PageResponse, UploadProgress } from '@/types/generated/common'
import type { AttachmentDto } from '@/types/generated/models'
import { apiClient } from '../apiClient'
import { TypedApiClient } from './index'
import i18next from 'i18next'

/**
 * 파일 업로드 요청 타입
 */
export interface FileUploadRequest {
  /** 업로드할 파일 */
  file: File
  /** 메시지 ID (선택사항) */
  messageId?: string
  /** 폴더 경로 (선택사항) */
  folder?: string
}

/**
 * 파일 업로드 응답 타입
 */
export interface FileUploadResponse {
  /** 업로드 성공 여부 */
  success: boolean
  /** 응답 메시지 */
  message?: string
  /** 업로드된 첨부파일 정보 (성공 시) */
  attachment?: AttachmentDto
}

/**
 * 다중 파일 업로드 진행률 콜백 타입
 */
export type MultipleUploadProgressCallback = (fileIndex: number, progress: UploadProgress) => void

/**
 * 단일 파일 업로드 진행률 콜백 타입
 */
export type UploadProgressCallback = (progress: UploadProgress) => void

/**
 * 파일 다운로드 URL 응답 타입
 */
export interface DownloadUrlResponse {
  /** 임시 다운로드 URL */
  downloadUrl: string
  /** URL 만료 시간 */
  expiresAt?: string
}

/**
 * 첨부파일 검색 파라미터
 */
export interface AttachmentSearchParams extends PageRequest {
  /** 검색 키워드 */
  keyword: string
  /** MIME 타입 필터 */
  mimeType?: string
  /** 파일 크기 필터 (최소) */
  minSize?: number
  /** 파일 크기 필터 (최대) */
  maxSize?: number
}

/**
 * 첨부파일 API 서비스 클래스
 * OpenAPI operations를 기반으로 한 타입 안전한 첨부파일 API 제공
 */
class AttachmentApiService {
  // ==================== 파일 업로드 ====================

  /**
   * 단일 파일을 업로드합니다.
   * MinIO를 통해 파일을 저장하고 메타데이터를 데이터베이스에 기록합니다.
   *
   * @param file 업로드할 파일
   * @param messageId 연결할 메시지 ID (선택사항)
   * @param onProgress 업로드 진행률 콜백
   * @returns Promise<AttachmentDto> 업로드된 첨부파일 정보
   *
   * @example
   * ```typescript
   * const file = fileInput.files[0]
   * const attachment = await attachmentApiService.uploadAttachment(
   *   file,
   *   'message-uuid',
   *   (progress) => console.log(`${progress.percentage}% 완료`)
   * )
   * console.log(`업로드 완료: ${attachment.originalName}`)
   * ```
   */
  async uploadAttachment(
    file: File,
    messageId?: string,
    onProgress?: UploadProgressCallback
  ): Promise<AttachmentDto> {
    const formData = new FormData()
    formData.append('file', file)
    if (messageId) {
      formData.append('messageId', messageId)
    }

    // operations['uploadAttachment']와 일치하는 요청 형식 사용
    const response = await apiClient.post<{ success: boolean; data: AttachmentDto }>(
      '/attachments/upload',
      formData,
      {
        headers: {
          'Content-Type': 'multipart/form-data',
        },
        // 업로드 진행률 추적
        onUploadProgress: (progressEvent: AxiosProgressEvent) => {
          if (progressEvent.total && onProgress) {
            const progress: UploadProgress = {
              loaded: progressEvent.loaded,
              total: progressEvent.total,
              percentage: Math.round((progressEvent.loaded * 100) / progressEvent.total),
            }

            // 속도 및 남은 시간 계산 (간단한 추정)
            if (progressEvent.loaded > 0) {
              const elapsed = Date.now() - (progressEvent as any).startTime || Date.now()
              progress.speed = progressEvent.loaded / (elapsed / 1000)
              progress.timeRemaining =
                (progressEvent.total - progressEvent.loaded) / (progress.speed || 1)
            }

            onProgress(progress)
          }
        },
      }
    )

    // 백엔드 ApiResponse 구조 처리
    if (response.data?.success) {
      return response.data.data
    } else {
      throw new Error(i18next.t('common:file.uploadFailed'))
    }
  }

  /**
   * 여러 파일을 동시에 업로드합니다.
   * 각 파일의 진행률을 개별적으로 추적할 수 있습니다.
   *
   * @param files 업로드할 파일 목록
   * @param messageId 연결할 메시지 ID (선택사항)
   * @param onProgress 각 파일의 진행률 콜백
   * @returns Promise<AttachmentDto[]> 업로드된 첨부파일 목록
   *
   * @example
   * ```typescript
   * const files = Array.from(fileInput.files)
   * const attachments = await attachmentApiService.uploadMultipleFiles(
   *   files,
   *   'message-uuid',
   *   (fileIndex, progress) => {
   *     console.log(`파일 ${fileIndex + 1}: ${progress.percentage}% 완료`)
   *   }
   * )
   * ```
   */
  async uploadMultipleFiles(
    files: File[],
    messageId?: string,
    onProgress?: MultipleUploadProgressCallback
  ): Promise<AttachmentDto[]> {
    const uploadPromises = files.map((file, index) => {
      const progressCallback = onProgress
        ? (progress: UploadProgress) => onProgress(index, progress)
        : undefined

      return this.uploadAttachment(file, messageId, progressCallback)
    })

    // 모든 파일 업로드를 병렬로 처리
    return Promise.all(uploadPromises)
  }

  // ==================== 파일 다운로드 ====================

  /**
   * 첨부파일을 다운로드합니다.
   *
   * @param attachmentId 첨부파일 ID
   * @returns Promise<Blob> 파일 데이터
   *
   * @example
   * ```typescript
   * const blob = await attachmentApiService.downloadAttachment('attachment-uuid')
   * const url = URL.createObjectURL(blob)
   * // URL을 사용하여 다운로드 링크 생성
   * ```
   */
  async downloadAttachment(attachmentId: string): Promise<Blob> {
    // operations['downloadAttachment']와 일치하는 응답 타입 사용
    return TypedApiClient.getBlob(`/attachments/${attachmentId}/download`)
  }

  /**
   * 첨부파일을 다운로드하고 자동으로 저장합니다.
   * 브라우저의 다운로드 기능을 사용하여 파일을 로컬에 저장합니다.
   *
   * @param attachmentId 첨부파일 ID
   * @param filename 저장할 파일명 (선택사항)
   * @returns Promise<void>
   *
   * @example
   * ```typescript
   * await attachmentApiService.downloadFile('attachment-uuid', 'document.pdf')
   * // 브라우저 다운로드 시작
   * ```
   */
  async downloadFile(attachmentId: string, filename?: string): Promise<void> {
    try {
      const blob = await this.downloadAttachment(attachmentId)

      // 파일명이 제공되지 않은 경우 첨부파일 정보에서 가져오기
      if (!filename) {
        const attachmentInfo = await this.getAttachmentInfo(attachmentId)
        filename = attachmentInfo?.originalName || 'download'
      }

      // Blob을 사용하여 다운로드 링크 생성
      const url = window.URL.createObjectURL(blob)
      const link = document.createElement('a')
      link.href = url
      link.download = filename
      document.body.appendChild(link)
      link.click()
      document.body.removeChild(link)
      window.URL.revokeObjectURL(url)
    } catch (error) {
      console.error('File download failed:', error)
      throw error
    }
  }

  /**
   * 첨부파일의 임시 다운로드 URL을 생성합니다.
   * MinIO의 사전 서명된 URL을 통해 직접 다운로드 링크를 제공합니다.
   *
   * @param attachmentId 첨부파일 ID
   * @returns Promise<string> 다운로드 URL
   */
  async getDownloadUrl(attachmentId: string): Promise<string> {
    const response = await TypedApiClient.get<DownloadUrlResponse>(
      `/attachments/${attachmentId}/download-url`
    )
    return response.downloadUrl
  }

  // ==================== 첨부파일 조회 ====================

  /**
   * 메시지에 첨부된 파일 목록을 조회합니다.
   *
   * @param messageId 메시지 ID
   * @returns Promise<AttachmentDto[]> 첨부파일 목록
   *
   * @example
   * ```typescript
   * const attachments = await attachmentApiService.getAttachmentsByMessage('message-uuid')
   * attachments.forEach(att => console.log(att.originalName, att.size))
   * ```
   */
  async getAttachmentsByMessage(messageId: string): Promise<AttachmentDto[]> {
    return TypedApiClient.get<AttachmentDto[]>(`/attachments/message/${messageId}`)
  }

  /**
   * 첨부파일의 상세 정보를 조회합니다.
   *
   * @param attachmentId 첨부파일 ID
   * @returns Promise<AttachmentDto> 첨부파일 정보
   */
  async getAttachmentInfo(attachmentId: string): Promise<AttachmentDto> {
    return TypedApiClient.get<AttachmentDto>(`/attachments/${attachmentId}`)
  }

  /**
   * 사용자의 모든 첨부파일 목록을 페이지네이션으로 조회합니다.
   *
   * @param params 페이징 및 정렬 파라미터
   * @returns Promise<PageResponse<AttachmentDto>> 첨부파일 목록
   */
  async getUserAttachments(params?: PageRequest): Promise<PageResponse<AttachmentDto>> {
    return TypedApiClient.getPage<AttachmentDto>('/attachments', { params })
  }

  // ==================== 첨부파일 관리 ====================

  /**
   * 첨부파일을 삭제합니다.
   * MinIO에서 파일을 삭제하고 데이터베이스에서 메타데이터를 제거합니다.
   *
   * @param attachmentId 첨부파일 ID
   * @returns Promise<void>
   *
   * @example
   * ```typescript
   * await attachmentApiService.deleteAttachment('attachment-uuid')
   * console.log('첨부파일이 삭제되었습니다.')
   * ```
   */
  async deleteAttachment(attachmentId: string): Promise<void> {
    return TypedApiClient.delete(`/attachments/${attachmentId}`)
  }

  // ==================== 검색 ====================

  /**
   * 첨부파일을 검색합니다.
   * 파일명, MIME 타입, 크기 등을 기준으로 검색할 수 있습니다.
   *
   * @param searchParams 검색 파라미터
   * @returns Promise<PageResponse<AttachmentDto>> 검색된 첨부파일 목록
   *
   * @example
   * ```typescript
   * const results = await attachmentApiService.searchAttachments({
   *   keyword: 'document',
   *   mimeType: 'application/pdf',
   *   page: 0,
   *   size: 20
   * })
   * ```
   */
  async searchAttachments(
    searchParams: AttachmentSearchParams
  ): Promise<PageResponse<AttachmentDto>> {
    return TypedApiClient.getPage<AttachmentDto>('/attachments/search', {
      params: searchParams,
    })
  }

  // ==================== 유틸리티 메서드 ====================

  /**
   * 파일 크기를 사람이 읽기 쉬운 형태로 포맷합니다.
   *
   * @param sizeBytes 바이트 크기
   * @returns string 포맷된 크기 (예: "1.2 MB")
   */
  formatFileSize(sizeBytes: number): string {
    if (sizeBytes === 0) return '0 B'

    const units = ['B', 'KB', 'MB', 'GB', 'TB']
    let size = sizeBytes
    let unitIndex = 0

    while (size >= 1024 && unitIndex < units.length - 1) {
      size /= 1024
      unitIndex++
    }

    return `${size.toFixed(1)} ${units[unitIndex]}`
  }

  /**
   * 파일 타입에 따른 아이콘 이름을 반환합니다.
   *
   * @param contentType MIME 타입
   * @returns string 아이콘 이름
   */
  getFileIcon(contentType: string): string {
    if (contentType.startsWith('image/')) return 'image'
    if (contentType.startsWith('video/')) return 'video'
    if (contentType.startsWith('audio/')) return 'audio'
    if (contentType.includes('pdf')) return 'file-text'
    if (contentType.includes('word') || contentType.includes('document')) return 'file-text'
    if (contentType.includes('excel') || contentType.includes('spreadsheet'))
      return 'file-spreadsheet'
    if (contentType.includes('powerpoint') || contentType.includes('presentation'))
      return 'file-presentation'
    if (contentType.includes('zip') || contentType.includes('archive')) return 'archive'
    return 'file'
  }

  /**
   * 파일 크기가 제한을 초과하는지 확인합니다.
   *
   * @param file 파일 객체
   * @param maxSizeBytes 최대 크기 (바이트, 기본값: 10MB)
   * @returns boolean 크기 제한 초과 여부
   */
  isFileSizeExceeded(file: File, maxSizeBytes: number = 10 * 1024 * 1024): boolean {
    return file.size > maxSizeBytes
  }

  /**
   * 허용된 파일 타입인지 확인합니다.
   *
   * @param file 파일 객체
   * @param allowedTypes 허용할 MIME 타입 패턴 배열
   * @returns boolean 허용된 타입 여부
   */
  isFileTypeAllowed(file: File, allowedTypes?: string[]): boolean {
    if (!allowedTypes || allowedTypes.length === 0) {
      return true // 제한이 없으면 모든 타입 허용
    }

    return allowedTypes.some((pattern) => {
      if (pattern.includes('*')) {
        // 와일드카드 패턴 처리 (예: image/*)
        const [type] = pattern.split('/')
        return file.type.startsWith(`${type}/`)
      }
      return file.type === pattern
    })
  }

  /**
   * 중복 파일명을 처리합니다.
   *
   * @param filename 원본 파일명
   * @param existingFiles 기존 파일 목록
   * @returns string 중복되지 않는 파일명
   */
  generateUniqueFilename(filename: string, existingFiles: string[]): string {
    if (!existingFiles.includes(filename)) {
      return filename
    }

    const dotIndex = filename.lastIndexOf('.')
    const name = dotIndex > 0 ? filename.substring(0, dotIndex) : filename
    const extension = dotIndex > 0 ? filename.substring(dotIndex) : ''

    let counter = 1
    let newFilename = `${name}_${counter}${extension}`

    while (existingFiles.includes(newFilename)) {
      counter++
      newFilename = `${name}_${counter}${extension}`
    }

    return newFilename
  }

  /**
   * 이미지 파일의 미리보기 URL을 생성합니다.
   *
   * @param file 파일 객체
   * @returns string | null 미리보기 URL (이미지가 아니면 null)
   */
  createPreviewUrl(file: File): string | null {
    if (!file.type.startsWith('image/')) {
      return null
    }
    return URL.createObjectURL(file)
  }

  /**
   * 파일 유효성을 종합적으로 검증합니다.
   *
   * @param file 파일 객체
   * @param options 검증 옵션
   * @returns { valid: boolean; errors: string[] } 검증 결과
   */
  validateFile(
    file: File,
    options: {
      maxSize?: number
      allowedTypes?: string[]
      allowedExtensions?: string[]
    } = {}
  ): { valid: boolean; errors: string[] } {
    const errors: string[] = []

    // 크기 검증
    if (options.maxSize && this.isFileSizeExceeded(file, options.maxSize)) {
      errors.push(i18next.t('common:file.sizeExceeded', { maxSize: this.formatFileSize(options.maxSize) }))
    }

    // 타입 검증
    if (options.allowedTypes && !this.isFileTypeAllowed(file, options.allowedTypes)) {
      errors.push(i18next.t('common:file.invalidType'))
    }

    // 확장자 검증
    if (options.allowedExtensions) {
      const fileExtension = file.name.split('.').pop()?.toLowerCase()
      if (!fileExtension || !options.allowedExtensions.includes(fileExtension)) {
        errors.push(
          i18next.t('common:file.invalidExtension', { allowed: options.allowedExtensions.join(', ') })
        )
      }
    }

    return {
      valid: errors.length === 0,
      errors,
    }
  }
}

/**
 * 첨부파일 API 서비스 인스턴스
 * 애플리케이션 전체에서 사용할 수 있는 싱글톤 인스턴스
 */
export const attachmentApiService = new AttachmentApiService()

/**
 * 기본 내보내기 (하위 호환성을 위해 유지)
 */
export default attachmentApiService

/**
 * 타입 내보내기 (중복 export 제거)
 */
