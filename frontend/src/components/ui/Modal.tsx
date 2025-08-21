import { X } from 'lucide-react'
import type React from 'react'
import { useUiTranslation } from '../../hooks/useTranslation'

interface ModalProps {
  isOpen: boolean
  onClose: () => void
  title: string
  children: React.ReactNode
  footer?: React.ReactNode
  size?: 'sm' | 'md' | 'lg' | 'xl' | 'full'
  className?: string
}

export default function Modal({
  isOpen,
  onClose,
  title,
  children,
  footer,
  size = 'lg',
  className = '',
}: ModalProps) {
  const { t: tUi } = useUiTranslation()
  if (!isOpen) return null

  const sizeClasses = {
    sm: 'max-w-md',
    md: 'max-w-lg',
    lg: 'max-w-4xl',
    xl: 'max-w-6xl',
    full: 'max-w-full mx-4',
  }

  return (
    <div className="fixed inset-0 z-50 overflow-y-auto">
      <div className="flex min-h-screen items-center justify-center p-4">
        {/* Backdrop */}
        <div
          className="fixed inset-0 bg-black bg-opacity-50 transition-opacity"
          onClick={onClose}
          aria-hidden="true"
        />

        {/* Modal */}
        <div
          className={`relative rounded-lg bg-white shadow-xl ${sizeClasses[size]} flex max-h-[90vh] w-full flex-col overflow-hidden ${className}`}
        >
          {/* Header */}
          <div className="flex items-center justify-between border-gray-200 border-b px-6 py-4">
            <h2 className="font-semibold text-gray-900 text-lg">{title}</h2>
            <button
              onClick={onClose}
              className="text-gray-400 transition-colors hover:text-gray-600"
            >
              <X className="h-5 w-5" />
            </button>
          </div>

          {/* Content */}
          <div className="flex-1 overflow-y-auto px-6 py-4">{children}</div>

          {/* Footer */}
          {footer && <div className="border-gray-200 border-t bg-gray-50 px-6 py-4">{footer}</div>}
        </div>
      </div>
    </div>
  )
}

// 모달 푸터 버튼 그룹 컴포넌트
export function ModalFooter({
  children,
  className = '',
}: {
  children: React.ReactNode
  className?: string
}) {
  return <div className={`flex items-center justify-end space-x-3 ${className}`}>{children}</div>
}

// 모달 취소 버튼
export function ModalCancelButton({
  onClick,
  children,
}: {
  onClick: () => void
  children?: React.ReactNode
}) {
  const { t: tUi } = useUiTranslation()
  const buttonText = children || tUi('modal.cancel')
  return (
    <button
      type="button"
      onClick={onClick}
      className="rounded-lg border border-gray-300 bg-white px-4 py-2 font-medium text-gray-700 text-sm transition-colors hover:bg-gray-50"
    >
      {buttonText}
    </button>
  )
}

// 모달 확인 버튼
export function ModalConfirmButton({
  onClick,
  disabled = false,
  loading = false,
  children,
  variant = 'primary',
}: {
  onClick?: () => void
  disabled?: boolean
  loading?: boolean
  children?: React.ReactNode
  variant?: 'primary' | 'danger'
}) {
  const { t: tUi } = useUiTranslation()
  const buttonText = children || tUi('modal.confirm')
  const variantClasses = {
    primary: 'bg-blue-600 hover:bg-blue-700 text-white',
    danger: 'bg-red-600 hover:bg-red-700 text-white',
  }

  return (
    <button
      type="submit"
      onClick={onClick}
      disabled={disabled || loading}
      className={`rounded-lg px-4 py-2 font-medium text-sm transition-colors disabled:cursor-not-allowed disabled:opacity-50 ${variantClasses[variant]}`}
    >
      {loading ? tUi('modal.processing') : buttonText}
    </button>
  )
}
