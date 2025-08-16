import { apiClient } from './api';
import { Notification, UnreadCount } from '../types/notification';

interface PaginatedResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
  numberOfElements: number;
  first: boolean;
  last: boolean;
}

export const notificationApi = {
  // 알림 목록 조회
  getNotifications: async (page = 0, size = 20): Promise<PaginatedResponse<Notification>> => {
    const response = await apiClient.get(`/notifications?page=${page}&size=${size}`);
    return response.data.data;
  },

  // 읽지 않은 알림 개수 조회
  getUnreadCount: async (): Promise<UnreadCount> => {
    const response = await apiClient.get('/notifications/unread-count');
    return response.data.data;
  },

  // 알림 읽음 처리
  markAsRead: async (notificationId: string): Promise<void> => {
    await apiClient.patch(`/notifications/${notificationId}/read`);
  },

  // 테스트 알림 발송
  sendTestNotification: async (title: string, content: string): Promise<void> => {
    await apiClient.post('/notifications/test', { title, content });
  },
};