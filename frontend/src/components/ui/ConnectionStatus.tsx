import { ExclamationTriangleIcon, WifiIcon } from '@heroicons/react/24/outline'
import type React from 'react'
import { useConnectionTranslation } from '../../hooks/useTranslation'
import { useNotificationStore } from '../../stores/notificationStore'

interface ConnectionStatusProps {
  className?: string
}

export const ConnectionStatus: React.FC<ConnectionStatusProps> = ({ className = '' }) => {
  const { t: tConnection } = useConnectionTranslation()
  const { isConnected } = useNotificationStore()

  if (isConnected) {
    return (
      <div className={`flex items-center space-x-2 text-green-600 ${className}`}>
        <WifiIcon className="h-4 w-4" />
        <span className="font-medium text-xs">{tConnection('connected')}</span>
      </div>
    )
  }

  return (
    <div className={`flex items-center space-x-2 text-red-600 ${className}`}>
      <ExclamationTriangleIcon className="h-4 w-4" />
              <span className="font-medium text-xs">{tConnection('disconnected')}</span>
    </div>
  )
}
