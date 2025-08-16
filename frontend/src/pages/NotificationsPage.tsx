import { BellIcon, CheckIcon, Cog6ToothIcon } from '@heroicons/react/24/outline'
import { formatDistanceToNow } from 'date-fns'
import { ko } from 'date-fns/locale'
import React, { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useNotificationStore } from '../stores/notificationStore'
import type { Notification } from '../types/notification'

export default function NotificationsPage() {
  const navigate = useNavigate()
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
  const [hasMore, setHasMore] = useState(true)

  useEffect(() => {
    loadNotifications(0, 20)
    loadUnreadCount()
  }, [])

  const handleLoadMore = async () => {
    const nextPage = page + 1
    try {
      await loadNotifications(nextPage, 20)
      setPage(nextPage)
    } catch (error) {
      console.error('추가 알림 로드 실패:', error)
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
      await sendTestNotification('테스트 알림', '이것은 테스트 알림입니다.')
    } catch (error) {
      console.error('테스트 알림 실패:', error)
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
        return '새 메일'
      case 'MESSAGE_STATUS_UPDATE':
        return '메일 상태'
      case 'MAILBOX_UPDATE':
        return '메일함 업데이트'
      case 'FILTER_EXECUTED':
        return '필터 실행'
      case 'SYSTEM_ALERT':
        return '시스템 알림'
      default:
        return '알림'
    }
  }

  return (
    <div className="max-w-4xl mx-auto">
      {/* 헤더 */}
      <div className="bg-white rounded-lg shadow-sm border border-gray-200 mb-6">
        <div className="px-6 py-4 border-b border-gray-200">
          <div className="flex items-center justify-between">
            <div className="flex items-center space-x-4">
              <BellIcon className="h-8 w-8 text-gray-600" />
              <div>
                <h1 className="text-2xl font-bold text-gray-900">알림</h1>
                <p className="text-sm text-gray-500">
                  실시간 알림 상태:
                  <span
                    className={`ml-2 px-2 py-1 rounded-full text-xs font-medium ${
                      isConnected ? 'bg-green-100 text-green-800' : 'bg-red-100 text-red-800'
                    }`}
                  >
                    {isConnected ? '연결됨' : '연결 끊김'}
                  </span>
                </p>
              </div>
              {unreadCount > 0 && (
                <div className="bg-blue-100 text-blue-800 text-sm px-3 py-1 rounded-full font-medium">
                  읽지 않음 {unreadCount}개
                </div>
              )}
            </div>
            <div className="flex items-center space-x-3">
              <button
                onClick={handleTestNotification}
                className="px-4 py-2 text-sm font-medium text-blue-600 bg-blue-50 border border-blue-200 rounded-md hover:bg-blue-100 transition-colors"
              >
                테스트 알림
              </button>
              <button
                onClick={() => setShowSettings(!showSettings)}
                className="p-2 text-gray-400 hover:text-gray-600 transition-colors"
                title="알림 설정"
              >
                <Cog6ToothIcon className="h-6 w-6" />
              </button>
            </div>
          </div>
        </div>

        {/* 설정 패널 */}
        {showSettings && (
          <div className="px-6 py-4 bg-gray-50 border-b border-gray-200">
            <h3 className="text-lg font-medium text-gray-900 mb-4">알림 설정</h3>
            <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
              {Object.entries({
                enabled: '알림 활성화',
                newMessage: '새 메일',
                messageStatus: '메일 상태 변경',
                filterExecution: '필터 실행',
                systemAlerts: '시스템 알림',
                desktop: '데스크톱 알림',
                sound: '소리 알림',
              }).map(([key, label]) => (
                <label key={key} className="flex items-center space-x-3">
                  <input
                    type="checkbox"
                    checked={settings[key as keyof typeof settings]}
                    onChange={(e) => updateSettings({ [key]: e.target.checked })}
                    className="rounded border-gray-300 text-blue-600 focus:ring-blue-500"
                  />
                  <span className="text-sm text-gray-700">{label}</span>
                </label>
              ))}
            </div>
          </div>
        )}
      </div>

      {/* 알림 목록 */}
      <div className="bg-white rounded-lg shadow-sm border border-gray-200">
        {isLoading && notifications.length === 0 ? (
          <div className="p-8 text-center">
            <div className="animate-spin rounded-full h-8 w-8 border-b-2 border-gray-900 mx-auto mb-4"></div>
            <p className="text-gray-500">알림을 불러오는 중...</p>
          </div>
        ) : notifications.length === 0 ? (
          <div className="p-12 text-center">
            <BellIcon className="h-16 w-16 mx-auto mb-4 text-gray-300" />
            <h3 className="text-lg font-medium text-gray-900 mb-2">알림이 없습니다</h3>
            <p className="text-gray-500">새로운 알림이 오면 여기에 표시됩니다.</p>
          </div>
        ) : (
          <div className="divide-y divide-gray-100">
            {notifications.map((notification) => (
              <div
                key={notification.id}
                onClick={() => handleNotificationClick(notification)}
                className={`p-6 hover:bg-gray-50 cursor-pointer transition-colors ${
                  !notification.isRead ? 'bg-blue-50 border-l-4 border-l-blue-500' : ''
                }`}
              >
                <div className="flex items-start space-x-4">
                  <div className="flex-shrink-0">
                    <div className="w-10 h-10 rounded-full bg-gray-100 flex items-center justify-center">
                      <span className="text-xl">{getNotificationIcon(notification.type)}</span>
                    </div>
                  </div>
                  <div className="flex-1 min-w-0">
                    <div className="flex items-center justify-between">
                      <div className="flex items-center space-x-2">
                        <h4
                          className={`text-sm font-medium truncate ${
                            !notification.isRead ? 'text-gray-900' : 'text-gray-600'
                          }`}
                        >
                          {notification.title}
                        </h4>
                        <span
                          className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${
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
                          className="ml-2 p-1 text-blue-600 hover:text-blue-800 transition-colors"
                          title="읽음 처리"
                        >
                          <CheckIcon className="h-5 w-5" />
                        </button>
                      )}
                    </div>
                    <p className="mt-1 text-sm text-gray-500">{notification.content}</p>
                    <div className="mt-2 flex items-center justify-between">
                      <span className="text-xs text-gray-400">
                        {formatDistanceToNow(new Date(notification.createdAt), {
                          addSuffix: true,
                          locale: ko,
                        })}
                      </span>
                      {notification.readAt && (
                        <span className="text-xs text-green-600">
                          읽음:{' '}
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
          <div className="p-4 border-t border-gray-200">
            <button
              onClick={handleLoadMore}
              disabled={isLoading}
              className="w-full py-2 px-4 text-sm font-medium text-blue-600 bg-blue-50 border border-blue-200 rounded-md hover:bg-blue-100 disabled:opacity-50 disabled:cursor-not-allowed transition-colors"
            >
              {isLoading ? '로딩 중...' : '더 보기'}
            </button>
          </div>
        )}
      </div>
    </div>
  )
}
