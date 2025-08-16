import { useState, useRef, useCallback, DragEvent } from 'react'
import { 
  FileUploadState, 
  FileUploadConfig, 
  DEFAULT_FILE_CONFIG,
  getFileIcon,
  formatFileSize,
  isValidFileType,
  isValidFileSize,
  generateFileId,
  createImagePreview
} from '../../types/file'
import toast from 'react-hot-toast'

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
  className = ''
}: FileUploadProps) {
  const config = { ...DEFAULT_FILE_CONFIG, ...userConfig }
  const [files, setFiles] = useState<FileUploadState[]>([])
  const [isDragOver, setIsDragOver] = useState(false)
  const fileInputRef = useRef<HTMLInputElement>(null)

  const updateFiles = useCallback((newFiles: FileUploadState[]) => {
    setFiles(newFiles)
    onFilesChange?.(newFiles)
  }, [onFilesChange])

  const validateFile = (file: File): string | null => {
    if (!isValidFileType(file, config.allowedTypes)) {
      return `지원하지 않는 파일 형식입니다: ${file.type}`
    }
    
    if (!isValidFileSize(file, config.maxFileSize)) {
      return `파일 크기가 너무 큽니다. 최대 ${formatFileSize(config.maxFileSize)}까지 가능합니다.`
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
      toast.error(`최대 ${config.maxFiles}개의 파일만 업로드할 수 있습니다.`)
      return
    }

    for (const file of filesArray) {
      const error = validateFile(file)
      
      if (error) {
        errors.push(`${file.name}: ${error}`)
        continue
      }

      // Check for duplicates
      const isDuplicate = files.some(f => 
        f.file.name === file.name && 
        f.file.size === file.size &&
        f.file.lastModified === file.lastModified
      )

      if (isDuplicate) {
        errors.push(`${file.name}: 이미 추가된 파일입니다.`)
        continue
      }

      const fileState: FileUploadState = {
        id: generateFileId(),
        file,
        progress: 0,
        status: 'pending'
      }

      // Create preview for images
      if (file.type.startsWith('image/')) {
        try {
          fileState.preview = await createImagePreview(file)
        } catch (error) {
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
      toast.success(`${filesToAdd.length}개의 파일이 추가되었습니다.`)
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
    const updatedFiles = files.filter(f => f.id !== fileId)
    updateFiles(updatedFiles)
    toast.success('파일이 제거되었습니다.')
  }

  const handleClick = () => {
    if (!disabled && fileInputRef.current) {
      fileInputRef.current.click()
    }
  }

  const retryUpload = (fileId: string) => {
    const updatedFiles = files.map(f => 
      f.id === fileId 
        ? { ...f, status: 'pending' as const, error: undefined, progress: 0 }
        : f
    )
    updateFiles(updatedFiles)
  }

  return (
    <div className={`space-y-4 ${className}`}>
      {/* Upload Area */}
      <div
        className={`
          relative border-2 border-dashed rounded-lg p-6 text-center transition-colors cursor-pointer
          ${isDragOver 
            ? 'border-blue-400 bg-blue-50' 
            : 'border-gray-300 hover:border-gray-400'
          }
          ${disabled ? 'opacity-50 cursor-not-allowed' : ''}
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
            <p className="text-sm font-medium text-gray-900">
              {isDragOver ? '파일을 놓아주세요' : '파일을 드래그하거나 클릭하여 업로드'}
            </p>
            <p className="text-xs text-gray-500 mt-1">
              최대 {config.maxFiles}개, 파일당 {formatFileSize(config.maxFileSize)} 이하
            </p>
          </div>
        </div>

        {isDragOver && (
          <div className="absolute inset-0 bg-blue-50 bg-opacity-50 rounded-lg flex items-center justify-center">
            <div className="text-blue-600 font-medium">파일을 놓아주세요</div>
          </div>
        )}
      </div>

      {/* File List */}
      {files.length > 0 && (
        <div className="space-y-2">
          <div className="flex items-center justify-between">
            <h3 className="text-sm font-medium text-gray-900">
              첨부된 파일 ({files.length}/{config.maxFiles})
            </h3>
            {files.length > 0 && (
              <button
                onClick={() => updateFiles([])}
                className="text-xs text-gray-500 hover:text-red-600 transition-colors"
              >
                모두 제거
              </button>
            )}
          </div>
          
          <div className="space-y-2 max-h-64 overflow-y-auto">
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
  const { file, progress, status, error, preview } = fileState
  
  return (
    <div className="flex items-center space-x-3 p-3 bg-gray-50 rounded-lg">
      {/* File Icon/Preview */}
      <div className="flex-shrink-0">
        {preview ? (
          <img 
            src={preview} 
            alt={file.name}
            className="w-10 h-10 object-cover rounded"
          />
        ) : (
          <div className="w-10 h-10 flex items-center justify-center bg-gray-200 rounded text-lg">
            {getFileIcon(file.type)}
          </div>
        )}
      </div>

      {/* File Info */}
      <div className="flex-1 min-w-0">
        <div className="flex items-center justify-between">
          <p className="text-sm font-medium text-gray-900 truncate">
            {file.name}
          </p>
          <span className="text-xs text-gray-500 ml-2">
            {formatFileSize(file.size)}
          </span>
        </div>
        
        {/* Progress Bar */}
        {status === 'uploading' && (
          <div className="mt-1">
            <div className="w-full bg-gray-200 rounded-full h-1.5">
              <div 
                className="bg-blue-600 h-1.5 rounded-full transition-all duration-300"
                style={{ width: `${progress}%` }}
              />
            </div>
            <p className="text-xs text-gray-500 mt-1">{progress}% 업로드 중...</p>
          </div>
        )}

        {/* Status Messages */}
        {status === 'completed' && (
          <p className="text-xs text-green-600 mt-1">업로드 완료</p>
        )}
        
        {status === 'error' && error && (
          <p className="text-xs text-red-600 mt-1">{error}</p>
        )}
      </div>

      {/* Actions */}
      <div className="flex items-center space-x-2">
        {status === 'error' && (
          <button
            onClick={onRetry}
            className="text-xs text-blue-600 hover:text-blue-800 font-medium"
          >
            재시도
          </button>
        )}
        
        <button
          onClick={onRemove}
          className="text-gray-400 hover:text-red-600 transition-colors"
          title="파일 제거"
        >
          <svg className="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M6 18L18 6M6 6l12 12" />
          </svg>
        </button>
      </div>
    </div>
  )
}