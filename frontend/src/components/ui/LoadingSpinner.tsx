import { cn } from '../../lib/utils'
import { useUiTranslation } from '../../hooks/useTranslation'

interface LoadingSpinnerProps {
  size?: 'small' | 'medium' | 'large'
  className?: string
}

export default function LoadingSpinner({ size = 'medium', className }: LoadingSpinnerProps) {
  const { t: tUi } = useUiTranslation()
  const sizeClasses = {
    small: 'w-4 h-4',
    medium: 'w-6 h-6',
    large: 'w-8 h-8',
  }

  return (
    <div
      className={cn(
        'animate-spin rounded-full border-2 border-gray-300 border-t-primary',
        sizeClasses[size],
        className
      )}
      role="status"
      aria-label={tUi('loadingSpinner.loading')}
    >
      <span className="sr-only">{tUi('loadingSpinner.loading')}</span>
    </div>
  )
}
