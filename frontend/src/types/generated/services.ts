/**
 * 자동 생성된 API 서비스 클라이언트
 * @generated 이 파일은 openapi-typescript-codegen으로 자동 생성됩니다.
 */

// Re-export types for compatibility
export * from './models'
export * from './schema'

/**
 * API 서비스 클라이언트들
 * 실제 구현은 typedApiClient.ts에서 제공됩니다.
 */
export interface ApiServices {
  auth: AuthService
  mail: MailService
  attachment: AttachmentService
  user: UserService
}

export interface AuthService {
  initiateGoogleLogin(): void
  mockLogin(loginData: { email: string; name: string }): Promise<TokenInfo>
  logout(): Promise<void>
  refreshToken(refreshToken: string): Promise<TokenInfo>
  getMe(): Promise<UserDto>
}

export interface MailService {
  getMailboxes(): Promise<MailboxDto[]>
  getMessages(params?: MessageQueryParams): Promise<PageResponse<MessageDto>>
  getMessage(messageId: string): Promise<MessageDto>
  sendMessage(message: SendMessageRequest): Promise<MessageDto>
  saveDraft(message: SendMessageRequest): Promise<MessageDto>
  replyToMessage(reply: ReplyRequest): Promise<MessageDto>
  replyAllToMessage(reply: ReplyRequest): Promise<MessageDto>
  forwardMessage(forward: ForwardRequest): Promise<MessageDto>
  markAsRead(messageId: string, isRead?: boolean): Promise<void>
  toggleStar(messageId: string, isStarred: boolean): Promise<void>
  moveMessage(messageId: string, targetMailboxId: string): Promise<void>
  deleteMessage(messageId: string, permanent?: boolean): Promise<void>
  searchMessages(keyword: string, params?: PageRequest): Promise<PageResponse<MessageDto>>
  getUnreadCount(): Promise<number>
}

export interface AttachmentService {
  uploadAttachment(file: File, messageId?: string): Promise<AttachmentDto>
  getAttachmentsByMessage(messageId: string): Promise<AttachmentDto[]>
  downloadAttachment(attachmentId: string): Promise<Blob>
  downloadFile(attachmentId: string, filename: string): Promise<void>
  deleteAttachment(attachmentId: string): Promise<void>
}

export interface UserService {
  getProfile(): Promise<UserDto>
  updateProfile(profile: Partial<UserDto>): Promise<UserDto>
  searchUsers(query: string): Promise<UserDto[]>
}

// Query parameter types
export interface MessageQueryParams extends PageRequest {
  mailboxId?: string
  sortBy?: string
  sortDir?: 'asc' | 'desc'
}

// Import common types
import type {
  PageRequest,
  PageResponse,
  TokenInfo
} from './common'

import type {
  AttachmentDto,
  ForwardRequest, 
  MailboxDto,
  MessageDto,
  ReplyRequest,
  SendMessageRequest,
  UserDto
} from './models'