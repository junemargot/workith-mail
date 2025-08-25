import { type DragEvent, useCallback, useRef, useState } from 'react'
import toast from 'react-hot-toast'
import { useUiTranslation } from '../../hooks/useTranslation'
import {
  createImagePreview,
  DEFAULT_FILE_CONFIG,
  type FileUploadConfig,
  type FileUploadState,
  formatFileSize,
  generateFileId,
  getFileIcon,
  isValidFileSize,
  isValidFileType,
} from '../../types/file'

interface FileUploadProps {
  onFilesChange?: (files: FileUploadState[]) => void
  config?: Partial<FileUploadConfig>
  disabled?: boolean
  className?: string
}

export default function FileUpload({
  onFilesChange,
  config: userConfig = {},
  disabled = false,
  className = '',
}: FileUploadProps) {
  const { t: tUi } = useUiTranslation()
  const config = { ...DEFAULT_FILE_CONFIG, ...userConfig }
  const [files, setFiles] = useState<FileUploadState[]>([])
  const [isDragOver, setIsDragOver] = useState(false)
  const fileInputRef = useRef<HTMLInputElement>(null)

  const updateFiles = useCallback(
    (newFiles: FileUploadState[]) => {
      setFiles(newFiles)
      onFilesChange?.(newFiles)
    },
    [onFilesChange]
  )

  const validateFile = (file: File): string | null => {
    if (!isValidFileType(file, config.allowedTypes)) {
      return tUi('fileUpload.unsupportedFormat', { type: file.type })
    }

    if (!isValidFileSize(file, config.maxFileSize)) {
      return tUi('fileUpload.fileTooLarge', { maxSize: formatFileSize(config.maxFileSize) })
    }

    return null
  }

  const processFiles = async (fileList: FileList | File[]) => {
    const filesToAdd: FileUploadState[] = []
    const errors: string[] = []

    // Convert FileList to Array
    const filesArray = Array.from(fileList)

    // Check total file count
    if (files.length + filesArray.length > config.maxFiles) {
      toast.error(tUi('fileUpload.maxFilesExceeded', { maxFiles: config.maxFiles }))
      return
    }

    for (const file of filesArray) {
      const error = validateFile(file)

      if (error) {
        errors.push(`${file.name}: ${error}`)
        continue
      }

      // Check for duplicates
      const isDuplicate = files.some(
        (f) =>
          f.file.name === file.name &&
          f.file.size === file.size &&
          f.file.lastModified === file.lastModified
      )

      if (isDuplicate) {
        errors.push(tUi('fileUpload.duplicateFile', { filename: file.name }))
        continue
      }

      const fileState: FileUploadState = {
        id: generateFileId(),
        file,
        progress: 0,
        status: 'pending',
      }

      // Create preview for images
      if (file.type.startsWith('image/')) {
        try {
          fileState.preview = await createImagePreview(file)
        } catch (_error) {
          console.warn('Failed to create preview for image:', file.name)
        }
      }

      filesToAdd.push(fileState)
    }

    if (errors.length > 0) {
      toast.error(errors.join('\n'))
    }

    if (filesToAdd.length > 0) {
      updateFiles([...files, ...filesToAdd])
      toast.success(tUi('fileUpload.filesAdded', { count: filesToAdd.length }))
    }
  }

  const handleFileSelect = (event: React.ChangeEvent<HTMLInputElement>) => {
    const selectedFiles = event.target.files
    if (selectedFiles && selectedFiles.length > 0) {
      processFiles(selectedFiles)
    }
    // Reset input value to allow selecting the same file again
    if (fileInputRef.current) {
      fileInputRef.current.value = ''
    }
  }

  const handleDragOver = (e: DragEvent<HTMLDivElement>) => {
    e.preventDefault()
    e.stopPropagation()
    if (!disabled && config.allowDragDrop) {
      setIsDragOver(true)
    }
  }

  const handleDragLeave = (e: DragEvent<HTMLDivElement>) => {
    e.preventDefault()
    e.stopPropagation()
    setIsDragOver(false)
  }

  const handleDrop = (e: DragEvent<HTMLDivElement>) => {
    e.preventDefault()
    e.stopPropagation()
    setIsDragOver(false)

    if (disabled || !config.allowDragDrop) return

    const droppedFiles = e.dataTransfer.files
    if (droppedFiles.length > 0) {
      processFiles(droppedFiles)
    }
  }

  const removeFile = (fileId: string) => {
    const updatedFiles = files.filter((f) => f.id !== fileId)
    updateFiles(updatedFiles)
    toast.success(tUi('fileUpload.fileRemoved'))
  }

  const handleClick = () => {
    if (!disabled && fileInputRef.current) {
      fileInputRef.current.click()
    }
  }

  const retryUpload = (fileId: string) => {
    const updatedFiles = files.map((f) =>
      f.id === fileId ? { ...f, status: 'pending' as const, error: undefined, progress: 0 } : f
    )
    updateFiles(updatedFiles)
  }

  return (
    <div className={`space-y-4 ${className}`}>
      {/* Upload Area */}
      <div
        className={`relative cursor-pointer rounded-lg border-2 border-dashed p-6 text-center transition-colors ${isDragOver ? 'border-blue-400 bg-blue-50' : 'border-gray-300 hover:border-gray-400'}
          ${disabled ? 'cursor-not-allowed opacity-50' : ''}
        `}
        onDragOver={handleDragOver}
        onDragLeave={handleDragLeave}
        onDrop={handleDrop}
        onClick={handleClick}
      >
        <input
          ref={fileInputRef}
          type="file"
          multiple
          accept={config.allowedTypes.join(',')}
          onChange={handleFileSelect}
          disabled={disabled}
          className="hidden"
        />

        <div className="space-y-2">
          <svg
            className="mx-auto h-12 w-12 text-gray-400"
            fill="none"
            stroke="currentColor"
            viewBox="0 0 24 24"
          >
            <path
              strokeLinecap="round"
              strokeLinejoin="round"
              strokeWidth={2}
              d="M7 16a4 4 0 01-.88-7.903A5 5 0 1115.9 6L16 6a5 5 0 011 9.9M15 13l-3-3m0 0l-3 3m3-3v12"
            />
          </svg>

          <div>
            <p className="font-medium text-gray-900 text-sm">
              {isDragOver ? tUi('fileUpload.dropFilesHere') : tUi('fileUpload.dragOrClickToUpload')}
            </p>
            <p className="mt-1 text-gray-500 text-xs">
              {tUi('fileUpload.maxFilesPerFile', { maxFiles: config.maxFiles, maxSize: formatFileSize(config.maxFileSize) })}
            </p>
          </div>
        </div>

        {isDragOver && (
          <div className="absolute inset-0 flex items-center justify-center rounded-lg bg-blue-50 bg-opacity-50">
            <div className="font-medium text-blue-600">{tUi('fileUpload.dropFilesHere')}</div>
          </div>
        )}
      </div>

      {/* File List */}
      {files.length > 0 && (
        <div className="space-y-2">
          <div className="flex items-center justify-between">
            <h3 className="font-medium text-gray-900 text-sm">
              {tUi('fileUpload.attachedFiles', { count: files.length, maxFiles: config.maxFiles })}
            </h3>
            {files.length > 0 && (
              <button
                onClick={() => updateFiles([])}
                className="text-gray-500 text-xs transition-colors hover:text-red-600"
              >
                {tUi('fileUpload.removeAll')}
              </button>
            )}
          </div>

          <div className="max-h-64 space-y-2 overflow-y-auto">
            {files.map((fileState) => (
              <FileUploadItem
                key={fileState.id}
                fileState={fileState}
                onRemove={() => removeFile(fileState.id)}
                onRetry={() => retryUpload(fileState.id)}
              />
            ))}
          </div>
        </div>
      )}
    </div>
  )
}

interface FileUploadItemProps {
  fileState: FileUploadState
  onRemove: () => void
  onRetry: () => void
}

function FileUploadItem({ fileState, onRemove, onRetry }: FileUploadItemProps) {
  const { t: tUi } = useUiTranslation()
  const { file, progress, status, error, preview } = fileState

  return (
    <div className="flex items-center space-x-3 rounded-lg bg-gray-50 p-3">
      {/* File Icon/Preview */}
      <div className="flex-shrink-0">
        {preview ? (
          <img src={preview} alt={file.name} className="h-10 w-10 rounded object-cover" />
        ) : (
          <div className="flex h-10 w-10 items-center justify-center rounded bg-gray-200 text-lg">
            {getFileIcon(file.type)}
          </div>
        )}
      </div>

      {/* File Info */}
      <div className="min-w-0 flex-1">
        <div className="flex items-center justify-between">
          <p className="truncate font-medium text-gray-900 text-sm">{file.name}</p>
          <span className="ml-2 text-gray-500 text-xs">{formatFileSize(file.size)}</span>
        </div>

        {/* Progress Bar */}
        {status === 'uploading' && (
          <div className="mt-1">
            <div className="h-1.5 w-full rounded-full bg-gray-200">
              <div
                className="h-1.5 rounded-full bg-blue-600 transition-all duration-300"
                style={{ width: `${progress}%` }}
              />
            </div>
            <p className="mt-1 text-gray-500 text-xs">{tUi('fileUpload.uploadProgress', { progress })}</p>
          </div>
        )}

        {/* Status Messages */}
        {status === 'completed' && <p className="mt-1 text-green-600 text-xs">{tUi('fileUpload.uploadComplete')}</p>}

        {status === 'error' && error && <p className="mt-1 text-red-600 text-xs">{error}</p>}
      </div>

      {/* Actions */}
      <div className="flex items-center space-x-2">
        {status === 'error' && (
          <button
            onClick={onRetry}
            className="font-medium text-blue-600 text-xs hover:text-blue-800"
          >
            {tUi('fileUpload.retry')}
          </button>
        )}

        <button
          onClick={onRemove}
          className="text-gray-400 transition-colors hover:text-red-600"
          title={tUi('fileUpload.removeFile')}
        >
          <svg className="h-4 w-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path
              strokeLinecap="round"
              strokeLinejoin="round"
              strokeWidth={2}
              d="M6 18L18 6M6 6l12 12"
            />
          </svg>
        </button>
      </div>
    </div>
  )
}
