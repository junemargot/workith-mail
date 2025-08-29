/**
 * MinIO 파일 업로드 메인 컴포넌트
 * Phase 1 MVP용 드래그 앤 드롭 및 파일 업로드 기능
 */

import { AlertCircle, FileText, Plus, Upload, X } from 'lucide-react'
import React, { useCallback, useEffect, useState } from 'react'
import { type FileRejection, useDropzone } from 'react-dropzone'
import toast from 'react-hot-toast'
import { useComposeTranslation } from '../../hooks/useTranslation'
import { cn } from '../../lib/utils'
import api from '../../services/api/index'
import type {
  Attachment,
  FileUploadItem,
  FileUploadProps,
  UploadStatus,
} from '../../types/attachment'

/**
 * 파일 크기를 읽기 쉬운 형태로 변환
 */
const formatFileSize = (bytes: number): string => {
  if (bytes === 0) return '0 Bytes'
  const k = 1024
  const sizes = ['Bytes', 'KB', 'MB', 'GB']
  const i = Math.floor(Math.log(bytes) / Math.log(k))
  return `${parseFloat((bytes / k ** i).toFixed(2))} ${sizes[i]}`
}

/**
 * UUIDv7 생성 함수 (간단한 버전)
 */
const generateId = (): string => {
  return Date.now().toString(36) + Math.random().toString(36).substr(2)
}

/**
 * FileUpload 메인 컴포넌트
 */
export const FileUpload: React.FC<FileUploadProps> = ({
  onUploadComplete,
  onUploadSuccess,
  onUploadError,
  maxFiles = 5,
  maxFileSize = 10 * 1024 * 1024, // 10MB
  acceptedFileTypes,
  disabled = false,
  className,
  messageId,
  completedAttachments = [],
  onRemoveAttachment,
}) => {
  const { t: tCompose } = useComposeTranslation()
  // 업로드 파일 목록 상태
  const [uploadItems, setUploadItems] = useState<FileUploadItem[]>([])

  // 전체 파일 수 계산 (업로드 중 + 완료 파일)
  const totalFileCount = uploadItems.length + completedAttachments.length
  const uploadingCount = uploadItems.filter(item => item.status === 'uploading').length
  const errorCount = uploadItems.filter(item => item.status === 'error').length

  // 업로드 완료 시 즉시 uploadItems에서 제거
  useEffect(() => {
    const completedIds = uploadItems
      .filter(item => item.status === 'success')
      .map(item => item.id)

    if (completedIds.length > 0) {
      // 완료된 항목들을 상위로 전달
      const completedAtts = uploadItems
        .filter(item => completedIds.includes(item.id))
        .map(item => item.attachment)
        .filter(Boolean) as Attachment[]

      if (completedAtts.length > 0) {
        onUploadComplete?.(completedAtts)
      }

      // 완료된 항목들을 uploadItems에서 제거
      setUploadItems(prev => prev.filter(item => !completedIds.includes(item.id)))
    }
  }, [uploadItems, onUploadComplete])

  /**
   * 개별 파일 업로드 함수
   */
  const uploadFile = useCallback(
    async (item: FileUploadItem) => {
      // 업로드 상태로 변경
      setUploadItems((prev) =>
        prev.map((i) => (i.id === item.id ? { ...i, status: 'uploading' } : i))
      )

      try {
        const response = await api.attachment.uploadAttachment(item.file, messageId)
        // 진행률을 100%로 설정 (api는 progress callback 미지원)
        setUploadItems((prev) => prev.map((i) => (i.id === item.id ? { ...i, progress: 100 } : i)))

        // api는 직접 AttachmentDto를 반환 - Attachment 타입으로 변환
        const attachment: Attachment = {
          id: response.id,
          displayName: response.originalFilename,
          contentType: response.contentType,
          formattedSize: formatFileSize(Number(response.sizeBytes)),
          downloadUrl: `/api/v1/attachments/${response.id}/download`,
          createdAt: response.uploadedAt,
        }

        // 업로드 성공
        setUploadItems((prev) =>
          prev.map((i) =>
            i.id === item.id ? { ...i, status: 'success', progress: 100, attachment } : i
          )
        )

        toast.success(tCompose('attachments.uploadComplete', { filename: item.file.name }))

        // 상위 컴포넌트에 성공 알림
        onUploadSuccess?.(attachment)
      
      } catch (error: unknown) {
        const errorMessage =
          error instanceof Error ? error.message : tCompose('attachments.uploadError', { filename: item.file.name, error: 'Unknown error' })

        setUploadItems((prev) =>
          prev.map((i) => (i.id === item.id ? { ...i, status: 'error', error: errorMessage } : i))
        )

        toast.error(tCompose('attachments.uploadError', { filename: item.file.name, error: errorMessage }))
        onUploadError?.(errorMessage)
      }
    },
    [
      onUploadError,
      messageId, // 상위 컴포넌트에 성공 알림
      onUploadSuccess,
    ]
  )

  /**
   * 파일 추가 함수
   */
  const addFiles = useCallback(
    (files: File[]) => {
      if(totalFileCount + files.length > maxFiles) {
        toast.error(tCompose('attachments.maxFilesExceeded', { maxFiles }))
        return
      }
      // 기존 파일명 목록 (중복 검사용)
      const existingFileNames = [
        ...uploadItems.map((item) => item.file.name),
        ...completedAttachments.map((att) => att.displayName)
      ]

      const newItems: FileUploadItem[] = files
        .map((file) => {
          // 파일 크기 검증
          if (api.attachment.isFileSizeExceeded(file, maxFileSize)) {
            toast.error(
              tCompose('attachments.fileTooLargeMax', { 
                filename: file.name, 
                maxSize: Math.round(maxFileSize / 1024 / 1024) 
              })
            )
            return null
          }

          // 파일 타입 검증
          if (!api.attachment.isFileTypeAllowed(file, acceptedFileTypes)) {
            toast.error(tCompose('attachments.invalidFileType', { filename: file.name }))
            return null
          }

          // 중복 파일명 처리
          const uniqueFileName = api.attachment.generateUniqueFilename(file.name, existingFileNames)
          const finalFile =
            uniqueFileName !== file.name
              ? new File([file], uniqueFileName, { type: file.type })
              : file

          existingFileNames.push(finalFile.name)

          return {
            id: generateId(),
            file: finalFile,
            status: 'pending' as UploadStatus,
            progress: 0,
          }
        })
        .filter(Boolean) as FileUploadItem[]

      if (newItems.length > 0) {
        setUploadItems((prev) => [...prev, ...newItems])
        // 자동으로 업로드 시작
        newItems.forEach((item) => {
          uploadFile(item)
        })
      }
    },
    [uploadItems, maxFiles, maxFileSize, acceptedFileTypes, uploadFile, totalFileCount, completedAttachments, ]
  )


  /**
   * 드롭존 설정
   */
  const onDrop = useCallback(
    (acceptedFiles: File[], rejectedFiles: FileRejection[]) => {
      // 거부된 파일들에 대한 에러 메시지
      rejectedFiles.forEach((rejection) => {
        const { file, errors } = rejection
        errors.forEach((error) => {
          switch (error.code) {
            case 'file-too-large':
              toast.error(tCompose('attachments.fileTooLarge', { filename: file.name }))
              break
            case 'file-invalid-type':
              toast.error(tCompose('attachments.invalidFileType', { filename: file.name }))
              break
            case 'too-many-files':
              toast.error(tCompose('attachments.maxFilesExceededDrop', { maxFiles }))
              break
            default:
              toast.error(`${file.name}: ${error.message}`)
          }
        })
      })

      // 허용된 파일들 추가
      if (acceptedFiles.length > 0) {
        addFiles(acceptedFiles)
      }
    },
    [addFiles, maxFiles]
  )

  /**
   * react-dropzone 훅
   */
  const { getRootProps, getInputProps, isDragActive, isDragAccept, isDragReject, open } =
    useDropzone({
      onDrop,
      accept: acceptedFileTypes
        ? Object.fromEntries(acceptedFileTypes.map((type) => [type, []]))
        : undefined,
      maxSize: maxFileSize,
      maxFiles: maxFiles - uploadItems.length,
      disabled: disabled || uploadingCount > 0,
      noClick: true, // 클릭 비활성화 (버튼으로만 파일 선택)
    })

  /**
   * 드롭존 스타일 클래스 계산
   */
  const dropzoneClassName = cn(
    'rounded-lg border-2 border-gray-300 border-dashed p-8 text-center transition-colors duration-200',
    {
      'border-blue-400 bg-blue-50': isDragActive && isDragAccept,
      'border-blue-300 bg-blue-25': isDragActive,
      'border-red-400 bg-red-50': isDragReject,
      'cursor-not-allowed opacity-50': disabled || uploadingCount > 0,
    },
    className
  )


  return (
    <div className="w-full">
      {/* 드래그 앤 드롭 영역 */}
      <div {...getRootProps()} className={dropzoneClassName}>
        <input {...getInputProps()} className="sr-only" />

        <div className="flex flex-col items-center gap-4">
          {/* 업로드 아이콘 */}
          <Upload className="h-12 w-12 text-gray-400" />

          {/* 안내 텍스트 */}
          <div className="text-center">
            <p className="font-medium text-gray-700 text-lg">
              {isDragActive ? tCompose('attachments.dragActive') : tCompose('attachments.dragInactive')}
            </p>
            <p className="text-gray-500 text-sm">
              {tCompose('attachments.uploadInfo', { 
                maxFiles, 
                maxSize: Math.round(maxFileSize / 1024 / 1024) 
              })}
              {acceptedFileTypes && acceptedFileTypes.length > 0 && (
                <span className="mt-1 block">{tCompose('attachments.allowedFormats', { formats: acceptedFileTypes.join(', ') })}</span>
              )}
            </p>
          </div>

          {/* 파일 선택 버튼 */}
          <button
            type="button"
            onClick={open}
            disabled={disabled || uploadingCount > 0 || uploadItems.length >= maxFiles}
            className="inline-flex items-center gap-2 rounded-lg bg-blue-600 px-4 py-2 text-white transition-colors hover:bg-blue-700 disabled:cursor-not-allowed disabled:opacity-50"
          >
            <Plus className="h-4 w-4" />
            {tCompose('attachments.selectFiles')}
          </button>
        </div>
      </div>

      {/* 업로드 진행 상태 */}
      {uploadingCount > 0 && (
        <div className="mt-4 rounded-lg border border-blue-200 bg-blue-50 p-3">
          <div className="flex items-center gap-2 text-blue-700">
            <div className="h-4 w-4 animate-spin rounded-full border-2 border-blue-500 border-t-transparent" />
            <span className="font-medium text-sm">{tCompose('attachments.uploading', { count: uploadingCount })}</span>
          </div>
        </div>
      )}

      {/* 업로드 통합 통계 */}
      {totalFileCount > 0 && (
        <div className="mt-4 flex justify-between border-t pt-3 text-gray-600 text-sm">
          <span>{tCompose('attachments.totalFiles', { count: totalFileCount })}</span>
          <span>
            {tCompose('attachments.completed', { count: completedAttachments.length })} | {tCompose('attachments.failed', { count: errorCount })}
          </span>
        </div>
      )}

      {/* 완료된 첨부파일 목록 */}
      {completedAttachments.length > 0 && (
        <div className="mt-4">
          <h4 className="mb-2 font-medium text-gray-700 text-sm">완료된 첨부파일</h4>
          <div className="space-y-2">
            {completedAttachments.map((attachment) => (
              <div
                key={attachment.id}
                className="flex items-center justify-between rounded-lg border border-green-200 bg-green-50 p-3"
              >
                <div className="flex items-center gap-3">
                  <FileText className="h-5 w-5 text-green-600" />
                  <div className="flex-1">
                    <p className="font-medium text-gray-900 text-sm">
                      {attachment.displayName}
                    </p>
                    <p className="text-gray-500 text-xs">{attachment.formattedSize}</p>
                  </div>
                </div>
                {onRemoveAttachment && (
                  <button
                    type="button"
                    onClick={() => onRemoveAttachment(attachment.id)}
                    className="flex h-6 w-6 items-center justify-center rounded-full text-red-500 hover:bg-red-100 hover:text-red-700"
                    title="첨부파일 제거"
                  >
                    <X className="h-4 w-4" />
                  </button>
                )}
              </div>
            ))}
          </div>
        </div>
      )}

      {/* 에러 상태 안내 */}
      {uploadItems.some((item) => item.status === 'error') && (
        <div className="mt-4 rounded-lg border border-red-200 bg-red-50 p-3">
          <div className="flex items-start gap-2 text-red-700">
            <AlertCircle className="mt-0.5 h-5 w-5 flex-shrink-0" />
            <div>
              <p className="font-medium text-sm">{tCompose('attachments.uploadFailed')}</p>
              <p className="mt-1 text-xs">
                {tCompose('attachments.retryMessage')}
              </p>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}

export default FileUpload
