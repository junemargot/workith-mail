import { BellIcon, CheckIcon, Cog6ToothIcon } from '@heroicons/react/24/outline'
import { BellIcon as BellSolidIcon } from '@heroicons/react/24/solid'
import { formatDistanceToNow } from 'date-fns'
import { ko } from 'date-fns/locale'
import type React from 'react'
import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useNotificationsTranslation } from '../../hooks/useTranslation'
import { useNotificationStore } from '../../stores/notificationStore'
import type { Notification } from '../../types/notification'

interface NotificationCenterProps {
  className?: string
}

export const NotificationCenter: React.FC<NotificationCenterProps> = ({ className = '' }) => {
  const navigate = useNavigate()
  const { t: tNotifications } = useNotificationsTranslation()
  const [isOpen, setIsOpen] = useState(false)
  const [showSettings, setShowSettings] = useState(false)
  const {
    notifications,
    unreadCount,
    isLoading,
    isConnected,
    settings,
    loadNotifications,
    loadUnreadCount,
    markAsRead,
    updateSettings,
    sendTestNotification,
  } = useNotificationStore()

  useEffect(() => {
    loadNotifications()
    loadUnreadCount()
  }, [loadNotifications, loadUnreadCount])

  const handleNotificationClick = async (notification: Notification) => {
    if (!notification.isRead) {
      await markAsRead(notification.id)
    }

    // 알림 타입에 따라 페이지 이동
    if (notification.referenceType === 'MESSAGE' && notification.referenceId) {
      // 메시지 상세 페이지로 이동
      navigate(`/message/${notification.referenceId}`)
      setIsOpen(false)
    }
  }

  const handleTestNotification = async () => {
    try {
      await sendTestNotification(tNotifications('testMessage'), tNotifications('testContent'))
    } catch (error) {
      console.error(tNotifications('page.testNotificationError'), error)
    }
  }

  const getNotificationIcon = (type: string) => {
    switch (type) {
      case 'NEW_MESSAGE':
        return '📧'
      case 'MESSAGE_STATUS_UPDATE':
        return '📝'
      case 'MAILBOX_UPDATE':
        return '📁'
      case 'FILTER_EXECUTED':
        return '🔄'
      case 'SYSTEM_ALERT':
        return '⚠️'
      default:
        return '💬'
    }
  }

  const getNotificationTypeText = (type: string) => {
    switch (type) {
      case 'NEW_MESSAGE':
        return tNotifications('types.newMessage')
      case 'MESSAGE_STATUS_UPDATE':
        return tNotifications('types.messageStatus')
      case 'MAILBOX_UPDATE':
        return tNotifications('types.mailboxUpdate')
      case 'FILTER_EXECUTED':
        return tNotifications('types.filterExecution')
      case 'SYSTEM_ALERT':
        return tNotifications('types.systemAlert')
      default:
        return tNotifications('types.notification')
    }
  }

  return (
    <div className={`relative ${className}`}>
      {/* 알림 벨 아이콘 */}
      <button
        onClick={() => setIsOpen(!isOpen)}
        className="relative p-2 text-gray-600 transition-colors hover:text-gray-900"
        title={tNotifications('title')}
      >
        {unreadCount > 0 ? (
          <BellSolidIcon className="h-6 w-6 text-blue-600" />
        ) : (
          <BellIcon className="h-6 w-6" />
        )}

        {/* 읽지 않은 알림 배지 */}
        {unreadCount > 0 && (
          <span className="-top-1 -right-1 absolute flex h-5 w-5 min-w-[20px] items-center justify-center rounded-full bg-red-500 text-white text-xs">
            {unreadCount > 99 ? '99+' : unreadCount}
          </span>
        )}

        {/* 연결 상태 표시 */}
        <div
          className={`absolute right-0 bottom-0 h-3 w-3 rounded-full border-2 border-white ${
            isConnected ? 'bg-green-500' : 'bg-red-500'
          }`}
          title={isConnected ? tNotifications('connected') : tNotifications('disconnected')}
        />
      </button>

      {/* 알림 드롭다운 */}
      {isOpen && (
        <div className="absolute right-0 z-50 mt-2 w-96 rounded-lg border border-gray-200 bg-white shadow-lg">
          {/* 헤더 */}
          <div className="flex items-center justify-between border-gray-200 border-b p-4">
            <div className="flex items-center space-x-2">
              <h3 className="font-semibold text-gray-900 text-lg">{tNotifications('title')}</h3>
              {unreadCount > 0 && (
                                  <span className="rounded-full bg-blue-100 px-2 py-1 text-blue-800 text-xs">
                    {tNotifications('count', { count: unreadCount })}
                  </span>
              )}
            </div>
            <div className="flex items-center space-x-2">
              <button
                onClick={() => setShowSettings(!showSettings)}
                className="p-1 text-gray-400 transition-colors hover:text-gray-600"
                title={tNotifications('settings')}
              >
                <Cog6ToothIcon className="h-5 w-5" />
              </button>
              <button
                onClick={handleTestNotification}
                className="rounded border border-blue-200 px-2 py-1 text-blue-600 text-xs transition-colors hover:border-blue-300 hover:text-blue-800"
              >
                {tNotifications('test')}
              </button>
            </div>
          </div>

          {/* 설정 패널 */}
          {showSettings && (
            <div className="border-gray-200 border-b bg-gray-50 p-4">
              <h4 className="mb-3 font-medium text-gray-900 text-sm">{tNotifications('settings')}</h4>
              <div className="space-y-2">
                {Object.entries({
                  enabled: tNotifications('settingsOptions.enabled'),
                  newMessage: tNotifications('settingsOptions.newMessage'),
                  messageStatus: tNotifications('settingsOptions.messageStatus'),
                  filterExecution: tNotifications('settingsOptions.filterExecution'),
                  systemAlerts: tNotifications('settingsOptions.systemAlerts'),
                  desktop: tNotifications('settingsOptions.desktop'),
                  sound: tNotifications('settingsOptions.sound'),
                }).map(([key, label]) => (
                  <label key={key} className="flex items-center space-x-2">
                    <input
                      type="checkbox"
                      checked={settings[key as keyof typeof settings]}
                      onChange={(e) => updateSettings({ [key]: e.target.checked })}
                      className="rounded border-gray-300"
                    />
                    <span className="text-gray-700 text-sm">{label}</span>
                  </label>
                ))}
              </div>
            </div>
          )}

          {/* 알림 목록 */}
          <div className="max-h-96 overflow-y-auto">
            {isLoading ? (
              <div className="p-4 text-center text-gray-500">
                <div className="mx-auto h-6 w-6 animate-spin rounded-full border-gray-900 border-b-2"></div>
                <p className="mt-2 text-sm">{tNotifications('loading')}</p>
              </div>
            ) : notifications.length === 0 ? (
              <div className="p-8 text-center text-gray-500">
                <BellIcon className="mx-auto mb-4 h-12 w-12 text-gray-300" />
                <p className="text-sm">{tNotifications('noNotifications')}</p>
              </div>
            ) : (
              <div className="divide-y divide-gray-100">
                {notifications.map((notification) => (
                  <div
                    key={notification.id}
                    onClick={() => handleNotificationClick(notification)}
                    className={`cursor-pointer p-4 transition-colors hover:bg-gray-50 ${
                      !notification.isRead ? 'border-l-4 border-l-blue-500 bg-blue-50' : ''
                    }`}
                  >
                    <div className="flex items-start space-x-3">
                      <div className="flex-shrink-0">
                        <span className="text-lg">{getNotificationIcon(notification.type)}</span>
                      </div>
                      <div className="min-w-0 flex-1">
                        <div className="flex items-center justify-between">
                          <p
                            className={`truncate font-medium text-sm ${
                              !notification.isRead ? 'text-gray-900' : 'text-gray-600'
                            }`}
                          >
                            {notification.title}
                          </p>
                          {!notification.isRead && (
                            <button
                              onClick={(e) => {
                                e.stopPropagation()
                                markAsRead(notification.id)
                              }}
                              className="ml-2 p-1 text-blue-600 hover:text-blue-800"
                              title={tNotifications('markAsRead')}
                            >
                              <CheckIcon className="h-4 w-4" />
                            </button>
                          )}
                        </div>
                        <p className="truncate text-gray-500 text-sm">{notification.content}</p>
                        <div className="mt-1 flex items-center justify-between">
                          <span className="text-gray-400 text-xs">
                            {getNotificationTypeText(notification.type)}
                          </span>
                          <span className="text-gray-400 text-xs">
                            {formatDistanceToNow(new Date(notification.createdAt), {
                              addSuffix: true,
                              locale: ko,
                            })}
                          </span>
                        </div>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>

          {/* 더 보기 버튼 */}
          {notifications.length > 0 && (
            <div className="border-gray-200 border-t p-4">
              <button
                onClick={() => {
                  setIsOpen(false)
                  // 알림 페이지로 이동
                  navigate('/notifications')
                }}
                className="w-full text-center font-medium text-blue-600 text-sm hover:text-blue-800"
              >
                {tNotifications('viewAll')}
              </button>
            </div>
          )}
        </div>
      )}

      {/* 배경 클릭시 닫기 */}
      {isOpen && <div className="fixed inset-0 z-40" onClick={() => setIsOpen(false)} />}
    </div>
  )
}
