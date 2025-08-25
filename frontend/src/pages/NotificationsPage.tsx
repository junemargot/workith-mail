import { BellIcon, CheckIcon, Cog6ToothIcon } from '@heroicons/react/24/outline'
import { formatDistanceToNow } from 'date-fns'
import { ko } from 'date-fns/locale'
import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useNotificationsTranslation } from '../hooks/useTranslation'
import { useNotificationStore } from '../stores/notificationStore'
import type { Notification } from '../types/notification'

export default function NotificationsPage() {
  const navigate = useNavigate()
  const { t: tNotifications } = useNotificationsTranslation()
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

  const [showSettings, setShowSettings] = useState(false)
  const [page, setPage] = useState(0)
  const [hasMore] = useState(true)

  useEffect(() => {
    loadNotifications(0, 20)
    loadUnreadCount()
  }, [loadNotifications, loadUnreadCount])

  const handleLoadMore = async () => {
    const nextPage = page + 1
    try {
      await loadNotifications(nextPage, 20)
      setPage(nextPage)
    } catch (error) {
      console.error(tNotifications('page.loadMoreError'), error)
    }
  }

  const handleNotificationClick = async (notification: Notification) => {
    if (!notification.isRead) {
      await markAsRead(notification.id)
    }

    // 알림 타입에 따라 페이지 이동
    if (notification.referenceType === 'MESSAGE' && notification.referenceId) {
      navigate(`/message/${notification.referenceId}`)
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
    <div className="mx-auto max-w-4xl">
      {/* 헤더 */}
      <div className="mb-6 rounded-lg border border-gray-200 bg-white shadow-sm">
        <div className="border-gray-200 border-b px-6 py-4">
          <div className="flex items-center justify-between">
            <div className="flex items-center space-x-4">
              <BellIcon className="h-8 w-8 text-gray-600" />
              <div>
                <h1 className="font-bold text-2xl text-gray-900">{tNotifications('page.title')}</h1>
                <p className="text-gray-500 text-sm">
                                      {tNotifications('page.realtimeStatus')}
                  <span
                    className={`ml-2 rounded-full px-2 py-1 font-medium text-xs ${
                      isConnected ? 'bg-green-100 text-green-800' : 'bg-red-100 text-red-800'
                    }`}
                  >
                                          {isConnected ? tNotifications('page.connected') : tNotifications('page.disconnected')}
                  </span>
                </p>
              </div>
              {unreadCount > 0 && (
                <div className="rounded-full bg-blue-100 px-3 py-1 font-medium text-blue-800 text-sm">
                  {tNotifications('page.unreadCount', { count: unreadCount })}
                </div>
              )}
            </div>
            <div className="flex items-center space-x-3">
              <button
                onClick={handleTestNotification}
                className="rounded-md border border-blue-200 bg-blue-50 px-4 py-2 font-medium text-blue-600 text-sm transition-colors hover:bg-blue-100"
              >
                {tNotifications('page.testNotification')}
              </button>
              <button
                onClick={() => setShowSettings(!showSettings)}
                className="p-2 text-gray-400 transition-colors hover:text-gray-600"
                title={tNotifications('settings')}
              >
                <Cog6ToothIcon className="h-6 w-6" />
              </button>
            </div>
          </div>
        </div>

        {/* 설정 패널 */}
        {showSettings && (
          <div className="border-gray-200 border-b bg-gray-50 px-6 py-4">
            <h3 className="mb-4 font-medium text-gray-900 text-lg">{tNotifications('page.settingsTitle')}</h3>
            <div className="grid grid-cols-2 gap-4 md:grid-cols-4">
              {Object.entries({
                enabled: tNotifications('settingsOptions.enabled'),
                newMessage: tNotifications('settingsOptions.newMessage'),
                messageStatus: tNotifications('settingsOptions.messageStatus'),
                filterExecution: tNotifications('settingsOptions.filterExecution'),
                systemAlerts: tNotifications('settingsOptions.systemAlerts'),
                desktop: tNotifications('settingsOptions.desktop'),
                sound: tNotifications('settingsOptions.sound'),
              }).map(([key, label]) => (
                <label key={key} className="flex items-center space-x-3">
                  <input
                    type="checkbox"
                    checked={settings[key as keyof typeof settings]}
                    onChange={(e) => updateSettings({ [key]: e.target.checked })}
                    className="rounded border-gray-300 text-blue-600 focus:ring-blue-500"
                  />
                  <span className="text-gray-700 text-sm">{label}</span>
                </label>
              ))}
            </div>
          </div>
        )}
      </div>

      {/* 알림 목록 */}
      <div className="rounded-lg border border-gray-200 bg-white shadow-sm">
        {isLoading && notifications.length === 0 ? (
          <div className="p-8 text-center">
            <div className="mx-auto mb-4 h-8 w-8 animate-spin rounded-full border-gray-900 border-b-2"></div>
            <p className="text-gray-500">{tNotifications('page.loadingNotifications')}</p>
          </div>
        ) : notifications.length === 0 ? (
          <div className="p-12 text-center">
            <BellIcon className="mx-auto mb-4 h-16 w-16 text-gray-300" />
            <h3 className="mb-2 font-medium text-gray-900 text-lg">{tNotifications('page.noNotificationsTitle')}</h3>
            <p className="text-gray-500">{tNotifications('page.noNotificationsDescription')}</p>
          </div>
        ) : (
          <div className="divide-y divide-gray-100">
            {notifications.map((notification) => (
              <div
                key={notification.id}
                onClick={() => handleNotificationClick(notification)}
                className={`cursor-pointer p-6 transition-colors hover:bg-gray-50 ${
                  !notification.isRead ? 'border-l-4 border-l-blue-500 bg-blue-50' : ''
                }`}
              >
                <div className="flex items-start space-x-4">
                  <div className="flex-shrink-0">
                    <div className="flex h-10 w-10 items-center justify-center rounded-full bg-gray-100">
                      <span className="text-xl">{getNotificationIcon(notification.type)}</span>
                    </div>
                  </div>
                  <div className="min-w-0 flex-1">
                    <div className="flex items-center justify-between">
                      <div className="flex items-center space-x-2">
                        <h4
                          className={`truncate font-medium text-sm ${
                            !notification.isRead ? 'text-gray-900' : 'text-gray-600'
                          }`}
                        >
                          {notification.title}
                        </h4>
                        <span
                          className={`inline-flex items-center rounded-full px-2.5 py-0.5 font-medium text-xs ${
                            notification.type === 'NEW_MESSAGE'
                              ? 'bg-green-100 text-green-800'
                              : notification.type === 'SYSTEM_ALERT'
                                ? 'bg-red-100 text-red-800'
                                : 'bg-gray-100 text-gray-800'
                          }`}
                        >
                          {getNotificationTypeText(notification.type)}
                        </span>
                      </div>
                      {!notification.isRead && (
                        <button
                          onClick={(e) => {
                            e.stopPropagation()
                            markAsRead(notification.id)
                          }}
                          className="ml-2 p-1 text-blue-600 transition-colors hover:text-blue-800"
                          title={tNotifications('markAsRead')}
                        >
                          <CheckIcon className="h-5 w-5" />
                        </button>
                      )}
                    </div>
                    <p className="mt-1 text-gray-500 text-sm">{notification.content}</p>
                    <div className="mt-2 flex items-center justify-between">
                      <span className="text-gray-400 text-xs">
                        {formatDistanceToNow(new Date(notification.createdAt), {
                          addSuffix: true,
                          locale: ko,
                        })}
                      </span>
                      {notification.readAt && (
                        <span className="text-green-600 text-xs">
                          {tNotifications('page.readAt')}{' '}
                          {formatDistanceToNow(new Date(notification.readAt), {
                            addSuffix: true,
                            locale: ko,
                          })}
                        </span>
                      )}
                    </div>
                  </div>
                </div>
              </div>
            ))}
          </div>
        )}

        {/* 더 보기 버튼 */}
        {notifications.length > 0 && hasMore && (
          <div className="border-gray-200 border-t p-4">
            <button
              onClick={handleLoadMore}
              disabled={isLoading}
              className="w-full rounded-md border border-blue-200 bg-blue-50 px-4 py-2 font-medium text-blue-600 text-sm transition-colors hover:bg-blue-100 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {isLoading ? tNotifications('page.loading') : tNotifications('page.loadMore')}
            </button>
          </div>
        )}
      </div>
    </div>
  )
}
