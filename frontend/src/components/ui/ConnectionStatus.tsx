import React from 'react';
import { WifiIcon, ExclamationTriangleIcon } from '@heroicons/react/24/outline';
import { useNotificationStore } from '../../stores/notificationStore';

interface ConnectionStatusProps {
  className?: string;
}

export const ConnectionStatus: React.FC<ConnectionStatusProps> = ({ className = '' }) => {
  const { isConnected } = useNotificationStore();

  if (isConnected) {
    return (
      <div className={`flex items-center space-x-2 text-green-600 ${className}`}>
        <WifiIcon className="h-4 w-4" />
        <span className="text-xs font-medium">실시간 연결됨</span>
      </div>
    );
  }

  return (
    <div className={`flex items-center space-x-2 text-red-600 ${className}`}>
      <ExclamationTriangleIcon className="h-4 w-4" />
      <span className="text-xs font-medium">연결 끊김</span>
    </div>
  );
};