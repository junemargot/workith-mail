/**
 * 자동 생성된 모델 타입 정의
 * @generated 이 파일은 OpenAPI 스펙에서 자동 생성됩니다.
 */

// Re-export types from common.ts for compatibility
export * from './common'

/**
 * 기본 엔티티 인터페이스
 */
export interface BaseEntity {
  id: string
  createdAt: string
  updatedAt: string
}

/**
 * 사용자 DTO
 */
export interface UserDto extends BaseEntity {
  email: string
  name: string
  profileImageUrl?: string
  role: 'ADMIN' | 'USER'
  status: 'ACTIVE' | 'INACTIVE'
  lastLoginAt?: string
}

/**
 * 메일박스 DTO
 */
export interface MailboxDto {
  id: string
  name: string
  type: 'INBOX' | 'SENT' | 'DRAFTS' | 'TRASH' | 'CUSTOM'
  unreadCount: number
  totalCount: number
  userId: string
  parentId?: string
  children?: MailboxDto[]
}

/**
 * 메시지 DTO
 */
export interface MessageDto {
  id: string
  messageId?: string
  threadId?: string
  userId?: string
  mailboxId: string
  subject: string
  fromAddress: string
  fromName?: string
  toAddresses: string[]
  ccAddresses?: string[]
  bccAddresses?: string[]
  replyTo?: string
  bodyText: string
  bodyHtml?: string
  priority?: number
  importance: 'LOW' | 'NORMAL' | 'HIGH'
  flags?: string[]
  labels?: string[]
  sizeBytes?: number
  hasAttachments?: boolean
  attachmentIds?: string[]
  attachmentCount?: number
  attachments?: AttachmentDto[]
  isRead: boolean
  isStarred: boolean
  isSpam?: boolean
  sentAt?: string
  receivedAt?: string
  createdAt?: string
  updatedAt?: string
}

/**
 * 첨부파일 DTO
 */
export interface AttachmentDto {
  id: string
  originalFilename: string
  filename: string
  contentType: string
  sizeBytes: number
  bucketName: string
  objectName: string
  messageId?: string
  uploadedAt: string
}

/**
 * 메시지 전송 요청 DTO
 */
export interface SendMessageRequest {
  subject: string
  toAddresses: string[]
  ccAddresses?: string[]
  bccAddresses?: string[]
  replyTo?: string
  bodyText: string
  bodyHtml?: string
  priority?: number
  importance?: 'LOW' | 'NORMAL' | 'HIGH'
  labels?: string[]
  attachmentIds?: string[]
}

/**
 * 답장 요청 DTO
 */
export interface ReplyRequest {
  originalMessageId: string
  subject: string
  bodyText: string
  bodyHtml?: string
  priority?: number
  importance?: 'LOW' | 'NORMAL' | 'HIGH'
  labels?: string[]
  attachmentIds?: string[]
}

/**
 * 전달 요청 DTO
 */
export interface ForwardRequest {
  originalMessageId: string
  toAddresses: string[]
  ccAddresses?: string[]
  bccAddresses?: string[]
  subject: string
  bodyText: string
  bodyHtml?: string
  priority?: number
  importance?: 'LOW' | 'NORMAL' | 'HIGH'
  labels?: string[]
  attachmentIds?: string[]
}

/**
 * 필터 관련 타입들
 */
export interface FilterDto {
  id: string
  name: string
  criteria: FilterCriteria
  actions: FilterAction[]
  isActive: boolean
  createdAt: string
  updatedAt: string
}

export interface FilterCriteria {
  field: 'SUBJECT' | 'FROM' | 'TO' | 'BODY' | 'HAS_ATTACHMENT'
  operator: 'CONTAINS' | 'EQUALS' | 'STARTS_WITH' | 'ENDS_WITH' | 'REGEX'
  value: string
}

export interface FilterAction {
  type: 'MOVE_TO_FOLDER' | 'MARK_AS_READ' | 'MARK_AS_STARRED' | 'DELETE' | 'ADD_LABEL'
  value?: string
}

/**
 * 템플릿 관련 타입들
 */
export interface TemplateDto {
  id: string
  name: string
  subject: string
  bodyText: string
  bodyHtml?: string
  category: TemplateCategory
  isActive: boolean
  createdAt: string
  updatedAt: string
}

export type TemplateCategory = 'GENERAL' | 'BUSINESS' | 'PERSONAL' | 'SYSTEM'

/**
 * 서명 관련 타입들
 */
export interface SignatureDto {
  id: string
  name: string
  content: string
  isDefault: boolean
  isActive: boolean
  createdAt: string
  updatedAt: string
}

/**
 * 알림 관련 타입들
 */
export interface NotificationDto {
  id: string
  type: 'NEW_MESSAGE' | 'SYSTEM' | 'WARNING' | 'ERROR'
  title: string
  message: string
  isRead: boolean
  createdAt: string
}