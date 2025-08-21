import { Client } from '@stomp/stompjs'
import toast from 'react-hot-toast'
import SockJS from 'sockjs-client'
import { useAuthStore } from '../stores/authStore'
import type { WebSocketMessage } from '../types/notification'
import i18next from 'i18next'

export class WebSocketService {
  private client: Client | null = null
  private reconnectAttempts = 0
  private maxReconnectAttempts = 5
  private reconnectInterval = 5000
  private connected = false
  private messageHandlers: Array<(message: WebSocketMessage) => void> = []
  private connectionStatusHandlers: Array<(connected: boolean) => void> = []

  constructor() {
    this.setupClient()
  }

  private setupClient() {
    const hostname = window.location.hostname
    const protocol = window.location.protocol === 'https:' ? 'https:' : 'http:'
    const wsUrl = hostname === 'localhost' 
      ? 'http://localhost:8082/ws'
      : `${protocol}//${hostname}/ws`
    
    this.client = new Client({
      webSocketFactory: () => new SockJS(wsUrl),
      connectHeaders: {},
      debug: (str) => {
        console.log('WebSocket Debug:', str)
      },
      reconnectDelay: this.reconnectInterval,
      heartbeatIncoming: 4000,
      heartbeatOutgoing: 4000,
    })

    this.client.onConnect = (frame) => {
      console.log(i18next.t('common:websocket.connectionSuccess'), frame)
      this.connected = true
      this.reconnectAttempts = 0
      this.notifyConnectionStatus(true)
      this.subscribeToNotifications()

      // 연결 확인 메시지 전송
      this.sendMessage('/app/connect', {})
    }

    this.client.onDisconnect = () => {
      console.log(i18next.t('common:websocket.connectionClosed'))
      this.connected = false
      this.notifyConnectionStatus(false)
    }

    this.client.onStompError = (frame) => {
      console.error('WebSocket STOMP 오류:', frame.headers.message, frame.body)
      this.connected = false
      this.notifyConnectionStatus(false)
      this.handleReconnect()
    }

    this.client.onWebSocketError = (error) => {
      console.error('WebSocket 오류:', error)
      this.connected = false
      this.notifyConnectionStatus(false)
      this.handleReconnect()
    }
  }

  private subscribeToNotifications() {
    if (!this.client || !this.connected) return

    // 개인 알림 큐 구독
    this.client.subscribe('/user/queue/notifications', (message) => {
      try {
        const wsMessage: WebSocketMessage = JSON.parse(message.body)
        console.log('알림 수신:', wsMessage)

        // 메시지 핸들러들에게 전달
        this.messageHandlers.forEach((handler) => {
          handler(wsMessage)
        })

        // 토스트 알림 표시
        this.showToastNotification(wsMessage)

        // 데스크톱 알림 표시
        this.showDesktopNotification(wsMessage)
      } catch (error) {
        console.error('알림 메시지 파싱 오류:', error)
      }
    })
  }

  private showToastNotification(message: WebSocketMessage) {
    const { type, title, content } = message

    switch (type) {
      case 'NEW_MESSAGE':
        toast.success(`📧 ${title}\n${content}`, {
          duration: 5000,
          position: 'top-right',
        })
        break
      case 'MESSAGE_STATUS_UPDATE':
        toast(`📝 ${title}\n${content}`, {
          duration: 3000,
          position: 'top-right',
        })
        break
      case 'MAILBOX_UPDATE':
        toast(`📁 ${title}\n${content}`, {
          duration: 3000,
          position: 'top-right',
        })
        break
      case 'SYSTEM_ALERT':
        toast.error(`⚠️ ${title}\n${content}`, {
          duration: 6000,
          position: 'top-right',
        })
        break
      default:
        toast(`💬 ${title}\n${content}`, {
          duration: 4000,
          position: 'top-right',
        })
    }
  }

  private async showDesktopNotification(message: WebSocketMessage) {
    if (!this.isDesktopNotificationEnabled()) return

    try {
      // 권한 요청
      if (Notification.permission === 'default') {
        await Notification.requestPermission()
      }

      if (Notification.permission === 'granted') {
        const notification = new Notification(message.title, {
          body: message.content,
          icon: '/favicon.ico',
          badge: '/favicon.ico',
          tag: `notification-${Date.now()}`,
          requireInteraction: message.type === 'NEW_MESSAGE',
        })

        notification.onclick = () => {
          window.focus()
          notification.close()

          // 메시지 타입에 따라 적절한 페이지로 이동
          if (
            message.type === 'NEW_MESSAGE' &&
            message.data &&
            typeof message.data === 'object' &&
            'id' in message.data
          ) {
            window.location.href = `/message/${message.data.id}`
          }
        }

        // 5초 후 자동 닫기
        setTimeout(() => notification.close(), 5000)
      }
    } catch (error) {
      console.error('데스크톱 알림 오류:', error)
    }
  }

  private isDesktopNotificationEnabled(): boolean {
    // 로컬 스토리지에서 설정 확인
    const settings = localStorage.getItem('notificationSettings')
    if (settings) {
      const parsed = JSON.parse(settings)
      return parsed.desktop && parsed.enabled
    }
    return true // 기본값
  }

  private handleReconnect() {
    if (this.reconnectAttempts >= this.maxReconnectAttempts) {
      console.error(i18next.t('common:websocket.maxReconnectExceeded'))
      toast.error(i18next.t('common:websocket.realtimeConnectionFailed'))
      return
    }

    this.reconnectAttempts++
    console.log(`${i18next.t('common:websocket.reconnectAttempt')} ${this.reconnectAttempts}/${this.maxReconnectAttempts}`)

    setTimeout(() => {
      if (!this.connected) {
        this.connect()
      }
    }, this.reconnectInterval * this.reconnectAttempts)
  }

  public connect() {
    if (this.connected || !this.client) return

    try {
      const authStore = useAuthStore.getState()
      if (!authStore.token) {
        console.warn('JWT 토큰이 없어 WebSocket 연결을 할 수 없습니다.')
        return
      }

      // JWT 토큰을 헤더에 추가
      this.client.connectHeaders = {
        Authorization: `Bearer ${authStore.token}`,
      }

      console.log('WebSocket 연결 시도...')
      this.client.activate()
    } catch (error) {
      console.error('WebSocket 연결 오류:', error)
      this.handleReconnect()
    }
  }

  public disconnect() {
    if (this.client && this.connected) {
      console.log(i18next.t('common:websocket.disconnecting'))
      this.client.deactivate()
      this.connected = false
      this.notifyConnectionStatus(false)
    }
  }

  public sendMessage(destination: string, body: any) {
    if (!this.client || !this.connected) {
      console.warn('WebSocket이 연결되지 않음')
      return
    }

    try {
      this.client.publish({
        destination,
        body: JSON.stringify(body),
      })
    } catch (error) {
      console.error('메시지 전송 오류:', error)
    }
  }

  public sendTestNotification(message: string) {
    this.sendMessage('/app/test', message)
  }

  public isConnected(): boolean {
    return this.connected
  }

  public onMessage(handler: (message: WebSocketMessage) => void) {
    this.messageHandlers.push(handler)

    // cleanup 함수 반환
    return () => {
      const index = this.messageHandlers.indexOf(handler)
      if (index > -1) {
        this.messageHandlers.splice(index, 1)
      }
    }
  }

  public onConnectionStatusChange(handler: (connected: boolean) => void) {
    this.connectionStatusHandlers.push(handler)

    // cleanup 함수 반환
    return () => {
      const index = this.connectionStatusHandlers.indexOf(handler)
      if (index > -1) {
        this.connectionStatusHandlers.splice(index, 1)
      }
    }
  }

  private notifyConnectionStatus(connected: boolean) {
    this.connectionStatusHandlers.forEach((handler) => {
      handler(connected)
    })
  }
}

// 싱글톤 인스턴스
export const webSocketService = new WebSocketService()
