/**
 * 파일 아이템 컴포넌트
 * 업로드된 파일의 정보와 상태를 표시하는 개별 아이템
 */

import {
  AlertCircle,
  Archive,
  CheckCircle,
  File,
  FileAudio,
  FileImage,
  FileText,
  FileVideo,
  RotateCcw,
  X,
  XCircle,
} from 'lucide-react'
import type React from 'react'
import { useComposeTranslation } from '../../hooks/useTranslation'
import { cn } from '../../lib/utils'
import type { FileItemProps } from '../../types/attachment'
import { formatFileSize, getFileIconType } from '../../types/attachment'

/**
 * 파일 타입에 따른 아이콘 반환
 */
const getFileIcon = (filename: string, className?: string) => {
  const iconType = getFileIconType(filename)
  const iconProps = { className: cn('h-5 w-5', className) }

  switch (iconType) {
    case 'image':
      return <FileImage {...iconProps} className={cn(iconProps.className, 'text-green-500')} />
    case 'video':
      return <FileVideo {...iconProps} className={cn(iconProps.className, 'text-red-500')} />
    case 'audio':
      return <FileAudio {...iconProps} className={cn(iconProps.className, 'text-purple-500')} />
    case 'archive':
      return <Archive {...iconProps} className={cn(iconProps.className, 'text-orange-500')} />
    case 'document':
    case 'spreadsheet':
    case 'presentation':
    case 'pdf':
    case 'text':
      return <FileText {...iconProps} className={cn(iconProps.className, 'text-blue-500')} />
    default:
      return <File {...iconProps} className={cn(iconProps.className, 'text-gray-500')} />
  }
}

/**
 * 업로드 상태에 따른 아이콘 반환
 */
const getStatusIcon = (status: string, className?: string) => {
  const iconProps = { className: cn('h-5 w-5', className) }

  switch (status) {
    case 'success':
      return <CheckCircle {...iconProps} className={cn(iconProps.className, 'text-green-500')} />
    case 'error':
      return <XCircle {...iconProps} className={cn(iconProps.className, 'text-red-500')} />
    case 'uploading':
      return (
        <div
          className={cn(
            'h-5 w-5 animate-spin rounded-full border-2 border-blue-500 border-t-transparent',
            className
          )}
        />
      )
    default:
      return <AlertCircle {...iconProps} className={cn(iconProps.className, 'text-yellow-500')} />
  }
}

/**
 * FileItem 컴포넌트
 */
export const FileItem: React.FC<FileItemProps> = ({ item, onRemove, onRetry }) => {
  const { t: tCompose } = useComposeTranslation()
  const { file, status, progress, error } = item

  /**
   * 파일 삭제 핸들러
   */
  const handleRemove = () => {
    onRemove(item.id)
  }

  /**
   * 재시도 핸들러
   */
  const handleRetry = () => {
    if (onRetry) {
      onRetry(item.id)
    }
  }

  return (
    <div
      className={cn('flex items-center gap-3 rounded-lg border bg-gray-50 p-3 transition-colors', {
        'border-green-200 bg-green-50': status === 'success',
        'border-red-200 bg-red-50': status === 'error',
        'border-blue-200 bg-blue-50': status === 'uploading',
        'border-gray-200': status === 'pending',
      })}
    >
      {/* 파일 아이콘 */}
      <div className="flex-shrink-0">{getFileIcon(file.name)}</div>

      {/* 파일 정보 */}
      <div className="min-w-0 flex-1">
        <div className="flex items-center gap-2">
          <p className="truncate font-medium text-gray-900 text-sm" title={file.name}>
            {file.name}
          </p>
          <span className="flex-shrink-0 text-gray-500 text-xs">{formatFileSize(file.size)}</span>
        </div>

        {/* 진행률 바 (업로드 중일 때만 표시) */}
        {status === 'uploading' && (
          <div className="mt-2">
            <div className="flex items-center gap-2">
              <div className="h-2 flex-1 rounded-full bg-gray-200">
                <div
                  className="h-2 rounded-full bg-blue-500 transition-all duration-300"
                  style={{ width: `${progress}%` }}
                />
              </div>
              <span className="font-medium text-gray-600 text-xs">{progress}%</span>
            </div>
          </div>
        )}

        {/* 에러 메시지 */}
        {status === 'error' && error && <p className="mt-1 text-red-600 text-xs">{error}</p>}

        {/* 성공 메시지 */}
        {status === 'success' && <p className="mt-1 text-green-600 text-xs">{tCompose('attachments.uploadCompleteStatus')}</p>}
      </div>

      {/* 상태 아이콘 및 액션 버튼 */}
      <div className="flex flex-shrink-0 items-center gap-2">
        {/* 상태 아이콘 */}
        {getStatusIcon(status)}

        {/* 재시도 버튼 (에러 상태일 때만 표시) */}
        {status === 'error' && onRetry && (
          <button
            type="button"
            onClick={handleRetry}
            className="p-1 text-gray-400 transition-colors hover:text-blue-500"
            title={tCompose('attachments.retry')}
          >
            <RotateCcw className="h-4 w-4" />
          </button>
        )}

        {/* 삭제 버튼 (업로드 중이 아닐 때만 표시) */}
        {status !== 'uploading' && (
          <button
            type="button"
            onClick={handleRemove}
            className="p-1 text-gray-400 transition-colors hover:text-red-500"
            title={tCompose('attachments.removeFile')}
          >
            <X className="h-4 w-4" />
          </button>
        )}
      </div>
    </div>
  )
}

/**
 * 파일 목록 컴포넌트
 * 여러 파일 아이템을 리스트로 표시
 */
interface FileListProps {
  items: Array<Parameters<typeof FileItem>[0]['item']>
  onRemove: (id: string) => void
  onRetry?: (id: string) => void
  className?: string
}

export const FileList: React.FC<FileListProps> = ({ items, onRemove, onRetry, className }) => {
  if (items.length === 0) {
    return null
  }

  return (
    <div className={cn('space-y-2', className)}>
      {items.map((item) => (
        <FileItem key={item.id} item={item} onRemove={onRemove} onRetry={onRetry} />
      ))}
    </div>
  )
}

export default FileItem
