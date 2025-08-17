/**
 * 타입 안전성이 보장된 알림 API 서비스
 *
 * OpenAPI 스펙에서 자동 생성된 타입들을 사용하여
 * 완전한 타입 안전성을 제공하는 알림 관련 API 클라이언트입니다.
 *
 * 지원하는 기능:
 * - 알림 조회 및 관리
 * - 알림 읽음 상태 관리
 * - 알림 설정 관리
 * - 실시간 알림 수신
 * - 알림 통계
 */

import type { PageRequest, PageResponse } from '@/types/generated/common'
import type { NotificationDto } from '@/types/generated/models'
import { TypedApiClient } from './index'

/**
 * 알림 생성 요청 타입
 */
export interface CreateNotificationRequest {
  /** 알림 타입 */
  type: 'NEW_MESSAGE' | 'SYSTEM' | 'WARNING' | 'ERROR'
  /** 알림 제목 */
  title: string
  /** 알림 메시지 */
  message: string
  /** 대상 사용자 ID (관리자용) */
  targetUserId?: string
}

/**
 * 알림 수정 요청 타입
 */
export interface UpdateNotificationRequest {
  /** 알림 제목 */
  title?: string
  /** 알림 메시지 */
  message?: string
  /** 읽음 여부 */
  isRead?: boolean
}

/**
 * 알림 검색 파라미터
 */
export interface NotificationSearchParams extends PageRequest {
  /** 알림 타입 필터 */
  type?: 'NEW_MESSAGE' | 'SYSTEM' | 'WARNING' | 'ERROR'
  /** 읽음 상태 필터 */
  isRead?: boolean
  /** 날짜 범위 필터 (시작) */
  dateFrom?: string
  /** 날짜 범위 필터 (끝) */
  dateTo?: string
}

/**
 * 알림 설정 타입
 */
export interface NotificationSettings {
  /** 새 메시지 알림 활성화 */
  enableNewMessageNotifications: boolean
  /** 시스템 알림 활성화 */
  enableSystemNotifications: boolean
  /** 경고 알림 활성화 */
  enableWarningNotifications: boolean
  /** 에러 알림 활성화 */
  enableErrorNotifications: boolean
  /** 이메일 알림 활성화 */
  enableEmailNotifications: boolean
  /** 푸시 알림 활성화 */
  enablePushNotifications: boolean
  /** 브라우저 알림 활성화 */
  enableBrowserNotifications: boolean
  /** 알림 음향 활성화 */
  enableSounds: boolean
  /** 조용한 시간 설정 */
  quietHours?: {
    enabled: boolean
    startTime: string // HH:mm 형식
    endTime: string // HH:mm 형식
  }
}

/**
 * 알림 통계 타입
 */
export interface NotificationStatistics {
  /** 전체 알림 수 */
  totalNotifications: number
  /** 읽지 않은 알림 수 */
  unreadNotifications: number
  /** 타입별 알림 수 */
  notificationsByType: Record<string, number>
  /** 최근 24시간 알림 수 */
  notificationsLast24h: number
  /** 최근 7일 알림 수 */
  notificationsLast7d: number
}

/**
 * 일괄 읽음 처리 요청 타입
 */
export interface BulkMarkAsReadRequest {
  /** 처리할 알림 ID 목록 */
  notificationIds: string[]
  /** 읽음 여부 */
  isRead: boolean
}

/**
 * 알림 API 서비스 클래스
 * OpenAPI operations를 기반으로 한 타입 안전한 알림 API 제공
 */
class NotificationApiService {
  // ==================== 알림 조회 ====================

  /**
   * 사용자의 알림 목록을 페이지네이션으로 조회합니다.
   *
   * @param params 검색 및 페이지네이션 파라미터
   * @returns Promise<PageResponse<NotificationDto>> 알림 목록
   *
   * @example
   * ```typescript
   * const notifications = await notificationApiService.getNotifications({
   *   page: 0,
   *   size: 20,
   *   isRead: false // 읽지 않은 알림만
   * })
   * ```
   */
  async getNotifications(
    params?: NotificationSearchParams
  ): Promise<PageResponse<NotificationDto>> {
    return TypedApiClient.getPage<NotificationDto>('/notifications', { params })
  }

  /**
   * 특정 알림의 상세 정보를 조회합니다.
   *
   * @param notificationId 알림 ID
   * @returns Promise<NotificationDto> 알림 상세 정보
   */
  async getNotification(notificationId: string): Promise<NotificationDto> {
    return TypedApiClient.get<NotificationDto>(`/notifications/${notificationId}`)
  }

  /**
   * 읽지 않은 알림 목록을 조회합니다.
   *
   * @param params 페이지네이션 파라미터
   * @returns Promise<PageResponse<NotificationDto>> 읽지 않은 알림 목록
   */
  async getUnreadNotifications(params?: PageRequest): Promise<PageResponse<NotificationDto>> {
    return TypedApiClient.getPage<NotificationDto>('/notifications/unread', { params })
  }

  /**
   * 읽지 않은 알림 개수를 조회합니다.
   *
   * @returns Promise<number> 읽지 않은 알림 개수
   *
   * @example
   * ```typescript
   * const unreadCount = await notificationApiService.getUnreadCount()
   * console.log(`읽지 않은 알림: ${unreadCount}개`)
   * ```
   */
  async getUnreadCount(): Promise<number> {
    return TypedApiClient.get<number>('/notifications/count/unread')
  }

  // ==================== 알림 관리 ====================

  /**
   * 새 알림을 생성합니다. (관리자용)
   *
   * @param request 알림 생성 요청
   * @returns Promise<NotificationDto> 생성된 알림
   */
  async createNotification(request: CreateNotificationRequest): Promise<NotificationDto> {
    return TypedApiClient.post<NotificationDto, CreateNotificationRequest>(
      '/notifications',
      request
    )
  }

  /**
   * 알림을 수정합니다.
   *
   * @param notificationId 알림 ID
   * @param request 알림 수정 요청
   * @returns Promise<NotificationDto> 수정된 알림
   */
  async updateNotification(
    notificationId: string,
    request: UpdateNotificationRequest
  ): Promise<NotificationDto> {
    return TypedApiClient.put<NotificationDto, UpdateNotificationRequest>(
      `/notifications/${notificationId}`,
      request
    )
  }

  /**
   * 알림을 삭제합니다.
   *
   * @param notificationId 알림 ID
   * @returns Promise<void>
   *
   * @example
   * ```typescript
   * await notificationApiService.deleteNotification('notification-uuid')
   * console.log('알림이 삭제되었습니다.')
   * ```
   */
  async deleteNotification(notificationId: string): Promise<void> {
    return TypedApiClient.delete(`/notifications/${notificationId}`)
  }

  // ==================== 읽음 상태 관리 ====================

  /**
   * 알림을 읽음으로 표시합니다.
   *
   * @param notificationId 알림 ID
   * @param isRead 읽음 여부 (기본값: true)
   * @returns Promise<void>
   *
   * @example
   * ```typescript
   * await notificationApiService.markAsRead('notification-uuid')
   * console.log('알림을 읽음으로 표시했습니다.')
   * ```
   */
  async markAsRead(notificationId: string, isRead: boolean = true): Promise<void> {
    return TypedApiClient.patch<void>(`/notifications/${notificationId}/read`, undefined, {
      params: { isRead },
    })
  }

  /**
   * 여러 알림의 읽음 상태를 일괄 변경합니다.
   *
   * @param request 일괄 읽음 처리 요청
   * @returns Promise<void>
   *
   * @example
   * ```typescript
   * await notificationApiService.bulkMarkAsRead({
   *   notificationIds: ['id1', 'id2', 'id3'],
   *   isRead: true
   * })
   * ```
   */
  async bulkMarkAsRead(request: BulkMarkAsReadRequest): Promise<void> {
    return TypedApiClient.patch<void, BulkMarkAsReadRequest>('/notifications/bulk/read', request)
  }

  /**
   * 모든 알림을 읽음으로 표시합니다.
   *
   * @returns Promise<void>
   *
   * @example
   * ```typescript
   * await notificationApiService.markAllAsRead()
   * console.log('모든 알림을 읽음으로 표시했습니다.')
   * ```
   */
  async markAllAsRead(): Promise<void> {
    return TypedApiClient.patch<void>('/notifications/all/read')
  }

  // ==================== 알림 설정 ====================

  /**
   * 사용자의 알림 설정을 조회합니다.
   *
   * @returns Promise<NotificationSettings> 알림 설정
   */
  async getNotificationSettings(): Promise<NotificationSettings> {
    return TypedApiClient.get<NotificationSettings>('/notifications/settings')
  }

  /**
   * 사용자의 알림 설정을 업데이트합니다.
   *
   * @param settings 알림 설정
   * @returns Promise<NotificationSettings> 업데이트된 알림 설정
   *
   * @example
   * ```typescript
   * const settings = await notificationApiService.updateNotificationSettings({
   *   enableNewMessageNotifications: true,
   *   enableBrowserNotifications: false,
   *   quietHours: {
   *     enabled: true,
   *     startTime: '22:00',
   *     endTime: '08:00'
   *   }
   * })
   * ```
   */
  async updateNotificationSettings(
    settings: Partial<NotificationSettings>
  ): Promise<NotificationSettings> {
    return TypedApiClient.put<NotificationSettings, Partial<NotificationSettings>>(
      '/notifications/settings',
      settings
    )
  }

  // ==================== 통계 ====================

  /**
   * 알림 통계를 조회합니다.
   *
   * @returns Promise<NotificationStatistics> 알림 통계
   *
   * @example
   * ```typescript
   * const stats = await notificationApiService.getStatistics()
   * console.log(`읽지 않은 알림: ${stats.unreadNotifications}개`)
   * ```
   */
  async getStatistics(): Promise<NotificationStatistics> {
    return TypedApiClient.get<NotificationStatistics>('/notifications/statistics')
  }

  // ==================== 일괄 작업 ====================

  /**
   * 여러 알림을 일괄 삭제합니다.
   *
   * @param notificationIds 삭제할 알림 ID 목록
   * @returns Promise<void>
   *
   * @example
   * ```typescript
   * await notificationApiService.bulkDeleteNotifications(['id1', 'id2', 'id3'])
   * console.log('선택된 알림들이 삭제되었습니다.')
   * ```
   */
  async bulkDeleteNotifications(notificationIds: string[]): Promise<void> {
    return TypedApiClient.delete('/notifications/bulk', {
      data: { notificationIds },
    })
  }

  /**
   * 오래된 알림을 정리합니다.
   *
   * @param daysOld 삭제할 알림의 기준 일수 (기본값: 30일)
   * @returns Promise<number> 삭제된 알림 개수
   *
   * @example
   * ```typescript
   * const deletedCount = await notificationApiService.cleanupOldNotifications(7)
   * console.log(`${deletedCount}개의 오래된 알림이 삭제되었습니다.`)
   * ```
   */
  async cleanupOldNotifications(daysOld: number = 30): Promise<number> {
    return TypedApiClient.post<number>(
      '/notifications/cleanup',
      {},
      {
        params: { daysOld },
      }
    )
  }

  // ==================== 유틸리티 메서드 ====================

  /**
   * 알림 타입을 한국어로 변환합니다.
   *
   * @param type 알림 타입
   * @returns string 한국어 타입 이름
   */
  getNotificationTypeLabel(type: NotificationDto['type']): string {
    const typeLabels: Record<NotificationDto['type'], string> = {
      NEW_MESSAGE: '새 메시지',
      SYSTEM: '시스템',
      WARNING: '경고',
      ERROR: '오류',
    }
    return typeLabels[type] || type
  }

  /**
   * 알림 타입에 따른 아이콘을 반환합니다.
   *
   * @param type 알림 타입
   * @returns string 아이콘 이름
   */
  getNotificationIcon(type: NotificationDto['type']): string {
    const iconMap: Record<NotificationDto['type'], string> = {
      NEW_MESSAGE: 'mail',
      SYSTEM: 'settings',
      WARNING: 'alert-triangle',
      ERROR: 'alert-circle',
    }
    return iconMap[type] || 'bell'
  }

  /**
   * 알림 타입에 따른 색상을 반환합니다.
   *
   * @param type 알림 타입
   * @returns string CSS 색상 클래스
   */
  getNotificationColor(type: NotificationDto['type']): string {
    const colorMap: Record<NotificationDto['type'], string> = {
      NEW_MESSAGE: 'text-blue-600',
      SYSTEM: 'text-gray-600',
      WARNING: 'text-yellow-600',
      ERROR: 'text-red-600',
    }
    return colorMap[type] || 'text-gray-600'
  }

  /**
   * 상대 시간을 한국어로 포맷합니다.
   *
   * @param createdAt 생성 시간 (ISO 문자열)
   * @returns string 상대 시간 (예: "2분 전", "1시간 전")
   */
  formatRelativeTime(createdAt: string): string {
    const now = new Date()
    const created = new Date(createdAt)
    const diffMs = now.getTime() - created.getTime()

    const diffMinutes = Math.floor(diffMs / (1000 * 60))
    const diffHours = Math.floor(diffMs / (1000 * 60 * 60))
    const diffDays = Math.floor(diffMs / (1000 * 60 * 60 * 24))

    if (diffMinutes < 1) {
      return '방금 전'
    } else if (diffMinutes < 60) {
      return `${diffMinutes}분 전`
    } else if (diffHours < 24) {
      return `${diffHours}시간 전`
    } else if (diffDays < 7) {
      return `${diffDays}일 전`
    } else {
      return created.toLocaleDateString('ko-KR')
    }
  }

  /**
   * 브라우저 알림 권한을 요청합니다.
   *
   * @returns Promise<boolean> 권한 승인 여부
   */
  async requestBrowserNotificationPermission(): Promise<boolean> {
    if (!('Notification' in window)) {
      console.warn('브라우저가 알림을 지원하지 않습니다.')
      return false
    }

    if (Notification.permission === 'granted') {
      return true
    } else if (Notification.permission !== 'denied') {
      const permission = await Notification.requestPermission()
      return permission === 'granted'
    }

    return false
  }

  /**
   * 브라우저 알림을 표시합니다.
   *
   * @param notification 알림 객체
   */
  showBrowserNotification(notification: NotificationDto): void {
    if (Notification.permission !== 'granted') {
      return
    }

    const browserNotification = new Notification(notification.title, {
      body: notification.message,
      icon: '/favicon.ico',
      tag: notification.id, // 같은 ID의 알림은 대체됨
    })

    // 3초 후 자동으로 닫기
    setTimeout(() => {
      browserNotification.close()
    }, 3000)

    // 클릭 시 알림을 읽음으로 표시
    browserNotification.onclick = () => {
      this.markAsRead(notification.id)
      browserNotification.close()
    }
  }
}

/**
 * 알림 API 서비스 인스턴스
 * 애플리케이션 전체에서 사용할 수 있는 싱글톤 인스턴스
 */
export const notificationApiService = new NotificationApiService()

/**
 * 기본 내보내기 (하위 호환성을 위해 유지)
 */
export default notificationApiService

/**
 * 타입 내보내기 (중복 export 제거)
 */
