import { create } from 'zustand'
import { notificationApi } from '../services/notificationApi'
import { webSocketService } from '../services/websocketService'
import type { Notification, NotificationSettings, WebSocketMessage } from '../types/notification'
import { logError } from '../utils/errorHandler'
import i18next from 'i18next'

interface NotificationStore {
  // 상태
  notifications: Notification[]
  unreadCount: number
  isLoading: boolean
  isConnected: boolean
  settings: NotificationSettings

  // 액션
  loadNotifications: (page?: number, size?: number) => Promise<void>
  loadUnreadCount: () => Promise<void>
  markAsRead: (notificationId: string) => Promise<void>
  handleWebSocketMessage: (message: WebSocketMessage) => void
  updateConnectionStatus: (connected: boolean) => void
  updateSettings: (settings: Partial<NotificationSettings>) => void
  sendTestNotification: (title: string, content: string) => Promise<void>

  // WebSocket 관리
  connect: () => void
  disconnect: () => void
}

const defaultSettings: NotificationSettings = {
  enabled: true,
  newMessage: true,
  messageStatus: true,
  filterExecution: true,
  systemAlerts: true,
  desktop: true,
  sound: false,
}

export const useNotificationStore = create<NotificationStore>((set, get) => ({
  // 초기 상태
  notifications: [],
  unreadCount: 0,
  isLoading: false,
  isConnected: false,
  settings: (() => {
    try {
      const saved = localStorage.getItem('notificationSettings')
      return saved ? { ...defaultSettings, ...JSON.parse(saved) } : defaultSettings
    } catch {
      return defaultSettings
    }
  })(),

  // 알림 목록 로드
  loadNotifications: async (page = 0, size = 20) => {
    set({ isLoading: true })
    try {
      const response = await notificationApi.getNotifications(page, size)
      set({
        notifications:
          page === 0 ? response.content : [...get().notifications, ...response.content],
        isLoading: false,
      })
    } catch (error) {
      logError(error, i18next.t('notifications.page.loadMoreError'))
      set({ isLoading: false })
    }
  },

  // 읽지 않은 개수 로드
  loadUnreadCount: async () => {
    try {
      const response = await notificationApi.getUnreadCount()
      set({ unreadCount: response.count })
    } catch (error) {
      logError(error, i18next.t('notifications.page.loadMoreError'))
    }
  },

  // 알림 읽음 처리
  markAsRead: async (notificationId: string) => {
    try {
      await notificationApi.markAsRead(notificationId)

      set((state) => ({
        notifications: state.notifications.map((notification) =>
          notification.id === notificationId
            ? { ...notification, isRead: true, readAt: new Date().toISOString() }
            : notification
        ),
        unreadCount: Math.max(0, state.unreadCount - 1),
      }))
    } catch (error) {
      logError(error, i18next.t('notifications.page.loadMoreError'))
    }
  },

  // WebSocket 메시지 처리
  handleWebSocketMessage: (message: WebSocketMessage) => {
    const { settings } = get()

    // 설정에 따라 알림 처리
    if (!settings.enabled) return

    switch (message.type) {
      case 'NEW_MESSAGE':
        if (settings.newMessage) {
          set((state) => ({ unreadCount: state.unreadCount + 1 }))
        }
        break
      case 'MESSAGE_STATUS_UPDATE':
        if (settings.messageStatus) {
          // 메시지 상태 업데이트 처리
        }
        break
      case 'MAILBOX_UPDATE':
        if (settings.filterExecution) {
          // 메일함 업데이트 처리
        }
        break
      case 'SYSTEM_ALERT':
        if (settings.systemAlerts) {
          // 시스템 알림 처리
        }
        break
    }
  },

  // 연결 상태 업데이트
  updateConnectionStatus: (connected: boolean) => {
    set({ isConnected: connected })
  },

  // 설정 업데이트
  updateSettings: (newSettings: Partial<NotificationSettings>) => {
    const updatedSettings = { ...get().settings, ...newSettings }
    set({ settings: updatedSettings })

    // 로컬 스토리지에 저장
    try {
      localStorage.setItem('notificationSettings', JSON.stringify(updatedSettings))
    } catch (error) {
      logError(error, i18next.t('notifications.page.loadMoreError'))
    }
  },

  // 테스트 알림 발송
  sendTestNotification: async (title: string, content: string) => {
    try {
      await notificationApi.sendTestNotification(title, content)
    } catch (error) {
      logError(error, i18next.t('notifications.page.testNotificationError'))
      throw error
    }
  },

  // WebSocket 연결
  connect: () => {
    webSocketService.connect()

    // 메시지 핸들러 등록
    webSocketService.onMessage(get().handleWebSocketMessage)

    // 연결 상태 핸들러 등록
    webSocketService.onConnectionStatusChange(get().updateConnectionStatus)
  },

  // WebSocket 연결 해제
  disconnect: () => {
    webSocketService.disconnect()
  },
}))
