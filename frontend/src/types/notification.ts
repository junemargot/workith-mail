export interface Notification {
  id: string;
  type: NotificationType;
  title: string;
  content: string;
  referenceId?: string;
  referenceType?: string;
  isRead: boolean;
  readAt?: string;
  createdAt: string;
}

export type NotificationType = 
  | 'NEW_MESSAGE'
  | 'MESSAGE_READ'
  | 'MESSAGE_MOVED'
  | 'MESSAGE_DELETED'
  | 'FILTER_EXECUTED'
  | 'SYSTEM_ALERT';

export interface WebSocketMessage {
  type: string;
  title: string;
  content: string;
  data?: any;
  timestamp: string;
}

export interface UnreadCount {
  count: number;
}

export interface NotificationSettings {
  enabled: boolean;
  newMessage: boolean;
  messageStatus: boolean;
  filterExecution: boolean;
  systemAlerts: boolean;
  desktop: boolean;
  sound: boolean;
}