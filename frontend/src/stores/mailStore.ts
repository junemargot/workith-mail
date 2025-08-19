import { create } from 'zustand'
import api from '../services/api/index'
import type { MailboxDto, MessageDto } from '../types/generated/models'
import { extractErrorMessage, logError } from '../utils/errorHandler'

// 백엔드 MessageDto를 기반으로 한 Message 타입 (호환성 유지)
export interface Message {
  id: string
  subject: string
  from: string // fromAddress에서 매핑
  fromName?: string
  fromAddress: string // 백엔드 필드
  to: string[] // toAddresses에서 매핑
  toAddresses: string[] // 백엔드 필드
  cc?: string[] // ccAddresses에서 매핑
  ccAddresses?: string[] // 백엔드 필드
  bcc?: string[] // bccAddresses에서 매핑
  bccAddresses?: string[] // 백엔드 필드
  body: string // bodyText에서 매핑
  bodyText: string // 백엔드 필드
  bodyHtml?: string
  attachments?: Attachment[]
  hasAttachments?: boolean
  attachmentIds?: string[]
  attachmentCount?: number
  isRead: boolean
  isStarred: boolean
  receivedAt: string
  sentAt?: string
  mailboxId: string
  size?: number
  sizeBytes?: number // 백엔드 필드
  createdAt?: string
  updatedAt?: string
}

export interface Attachment {
  id: string
  filename?: string // Legacy support
  displayName?: string // New field from backend
  size?: number // Legacy support
  formattedSize?: string // New field from backend
  mimeType?: string // Legacy support
  contentType?: string // New field from backend
  downloadUrl?: string
  fileType?: string
  createdAt?: string
  isInline?: boolean
}

// 백엔드 MailboxDto를 기반으로 한 Mailbox 타입 (호환성 유지)
export interface Mailbox {
  id: string
  name: string
  type: 'INBOX' | 'SENT' | 'DRAFTS' | 'TRASH' | 'CUSTOM'
  messageCount: number // totalCount에서 매핑
  totalCount: number // 백엔드 필드
  unreadCount: number
  userId?: string // 백엔드 필드
  parentId?: string // 백엔드 필드
  children?: Mailbox[] // 백엔드 필드
}

/**
 * 메시지 발송 요청 인터페이스
 * typedApiClient의 SendMessageRequest와 동기화
 */
export interface SendMessageRequest {
  toAddresses: string[] // 백엔드 필드명과 일치
  ccAddresses?: string[] // 백엔드 필드명과 일치
  bccAddresses?: string[] // 백엔드 필드명과 일치
  subject: string
  bodyText: string // 백엔드 필드명과 일치
  bodyHtml?: string
  priority?: number
  importance?: 'LOW' | 'NORMAL' | 'HIGH'
  attachments?: File[] // 프론트엔드 전용 (업로드 전)
  attachmentIds?: string[] // MinIO 업로드 완료된 첨부파일 ID 목록
  labels?: string[]
  replyTo?: string
}

export interface ReplyRequest {
  originalMessageId: string
  subject: string
  bodyText: string
  bodyHtml?: string
  priority?: number
  importance?: 'LOW' | 'NORMAL' | 'HIGH'
}

/**
 * 메시지 전달 요청 인터페이스
 * typedApiClient의 ForwardRequest와 동기화
 */
export interface ForwardRequest {
  originalMessageId: string
  toAddresses: string[] // 백엔드 필드명과 일치
  ccAddresses?: string[] // 백엔드 필드명과 일치
  bccAddresses?: string[] // 백엔드 필드명과 일치
  subject: string
  bodyText: string
  bodyHtml?: string
  priority?: number
  importance?: 'LOW' | 'NORMAL' | 'HIGH'
  labels?: string[]
  attachmentIds?: string[]
}

interface MailState {
  mailboxes: Mailbox[]
  messages: Message[]
  currentMailbox: string | null
  selectedMessage: Message | null
  isLoading: boolean
  error: string | null
  pagination: {
    currentPage: number
    totalPages: number
    totalItems: number
    itemsPerPage: number
  }
}

interface MailActions {
  fetchMailboxes: () => Promise<void>
  fetchMessages: (mailboxId: string, page?: number) => Promise<void>
  fetchMessagesByType: (mailboxType: string, page?: number) => Promise<void>
  getMailboxByType: (type: string) => Mailbox | null
  sendMessage: (message: SendMessageRequest) => Promise<void>
  replyToMessage: (reply: ReplyRequest) => Promise<void>
  replyAllToMessage: (reply: ReplyRequest) => Promise<void>
  forwardMessage: (forward: ForwardRequest) => Promise<void>
  saveDraft: (message: SendMessageRequest) => Promise<void>
  selectMessage: (messageId: string) => Promise<void>
  markAsRead: (messageId: string) => Promise<void>
  markAsUnread: (messageId: string) => Promise<void>
  toggleStar: (messageId: string) => Promise<void>
  deleteMessage: (messageId: string) => Promise<void>
  searchMessages: (query: string) => Promise<void>
  clearError: () => void
}

export type MailStore = MailState & MailActions

export const useMailStore = create<MailStore>((set, get) => ({
  // State
  mailboxes: [],
  messages: [],
  currentMailbox: null,
  selectedMessage: null,
  isLoading: false,
  error: null,
  pagination: {
    currentPage: 1,
    totalPages: 1,
    totalItems: 0,
    itemsPerPage: 20,
  },

  // Actions
  fetchMailboxes: async () => {
    console.log('[MailStore] fetchMailboxes called')
    set({ isLoading: true, error: null })

    try {
      const mailboxesData = await typedApi.mail.getMailboxes()
      console.log('[MailStore] Mailboxes fetched:', mailboxesData.length)
      // MailboxDto를 Mailbox로 변환
      const mailboxes: Mailbox[] = mailboxesData.map((mailbox: MailboxDto) => ({
        id: mailbox.id,
        name: mailbox.name,
        type: mailbox.type,
        messageCount: mailbox.totalCount, // 백엔드 필드명 totalCount 사용
        totalCount: mailbox.totalCount, // 표준 필드명
        unreadCount: mailbox.unreadCount,
        userId: mailbox.userId,
        parentId: mailbox.parentId,
        children: mailbox.children?.map((child) => ({
          id: child.id,
          name: child.name,
          type: child.type,
          messageCount: child.totalCount, // 백엔드 필드명 totalCount 사용
          totalCount: child.totalCount, // 표준 필드명
          unreadCount: child.unreadCount,
          userId: child.userId,
          parentId: child.parentId,
        })),
      }))
      set({
        mailboxes,
        isLoading: false,
      })
    } catch (error) {
      logError(error, 'fetchMailboxes')
      set({
        error: extractErrorMessage(error),
        isLoading: false,
      })
    }
  },

  fetchMessages: async (mailboxId: string, page = 1) => {
    set({ isLoading: true, error: null, currentMailbox: mailboxId })

    try {
      // 프론트엔드는 1부터 시작하지만 백엔드는 0부터 시작
      const responseData = await api.mail.getMessages({ mailboxId, page: page - 1, size: 20 })

      // MessageDto를 Message로 변환
      const messagesData = responseData.content || []
      const messages: Message[] = messagesData.map((msg: MessageDto) => ({
        id: msg.id,
        subject: msg.subject,
        from: msg.fromAddress,
        fromName: msg.fromName,
        fromAddress: msg.fromAddress,
        to: msg.toAddresses,
        toAddresses: msg.toAddresses,
        cc: msg.ccAddresses,
        ccAddresses: msg.ccAddresses,
        bcc: msg.bccAddresses,
        bccAddresses: msg.bccAddresses,
        body: msg.bodyText,
        bodyText: msg.bodyText,
        bodyHtml: msg.bodyHtml,
        attachments: msg.attachments,
        hasAttachments: msg.hasAttachments,
        attachmentIds: msg.attachmentIds,
        attachmentCount: msg.attachmentCount,
        isRead: msg.isRead,
        isStarred: msg.isStarred,
        receivedAt: msg.receivedAt || msg.createdAt || '',
        sentAt: msg.sentAt,
        mailboxId: msg.mailboxId,
        size: msg.sizeBytes,
        sizeBytes: msg.sizeBytes,
        createdAt: msg.createdAt,
        updatedAt: msg.updatedAt,
      }))

      set({
        messages,
        pagination: {
          currentPage: (responseData.number || 0) + 1,
          totalPages: responseData.totalPages || 1,
          totalItems: responseData.totalElements || messages.length,
          itemsPerPage: responseData.size || 20,
        },
        isLoading: false,
      })
    } catch (error) {
      logError(error, 'fetchMessages')
      set({
        error: extractErrorMessage(error),
        isLoading: false,
      })
    }
  },

  fetchMessagesByType: async (mailboxType: string, page = 1) => {
    const state = get()

    // mailboxes가 아직 로드되지 않았다면 먼저 로드
    if (state.mailboxes.length === 0) {
      await get().fetchMailboxes()
    }

    const mailbox = get().getMailboxByType(mailboxType)
    if (!mailbox) {
      set({
        error: `${mailboxType} 메일함을 찾을 수 없습니다.`,
        isLoading: false,
      })
      return
    }

    await get().fetchMessages(mailbox.id, page)
  },

  getMailboxByType: (type: string) => {
    const mailboxes = get().mailboxes

    // URL 타입(소문자)을 백엔드 타입(대문자)으로 매핑
    const typeMap: { [key: string]: string } = {
      inbox: 'INBOX',
      sent: 'SENT',
      drafts: 'DRAFTS',
      trash: 'TRASH',
    }

    const mappedType = typeMap[type.toLowerCase()]
    if (!mappedType) return null

    return mailboxes.find((mailbox) => mailbox.type === mappedType) || null
  },

  sendMessage: async (message: SendMessageRequest) => {
    set({ isLoading: true, error: null })

    try {
      await api.mail.sendMessage(message)
      set({ isLoading: false })
    } catch (error) {
      logError(error, 'sendMessage')
      set({
        error: extractErrorMessage(error),
        isLoading: false,
      })
      throw error
    }
  },

  replyToMessage: async (reply: ReplyRequest) => {
    set({ isLoading: true, error: null })

    try {
      await api.mail.replyToMessage(reply)
      set({ isLoading: false })
    } catch (error) {
      logError(error, 'replyToMessage')
      set({
        error: extractErrorMessage(error),
        isLoading: false,
      })
      throw error
    }
  },

  replyAllToMessage: async (reply: ReplyRequest) => {
    set({ isLoading: true, error: null })

    try {
      await api.mail.replyAllToMessage(reply)
      set({ isLoading: false })
    } catch (error) {
      logError(error, 'replyAllToMessage')
      set({
        error: extractErrorMessage(error),
        isLoading: false,
      })
      throw error
    }
  },

  forwardMessage: async (forward: ForwardRequest) => {
    set({ isLoading: true, error: null })

    try {
      await api.mail.forwardMessage(forward)
      set({ isLoading: false })
    } catch (error) {
      logError(error, 'forwardMessage')
      set({
        error: extractErrorMessage(error),
        isLoading: false,
      })
      throw error
    }
  },

  saveDraft: async (message: SendMessageRequest) => {
    set({ isLoading: true, error: null })

    try {
      await api.mail.saveDraft(message)
      set({ isLoading: false })
    } catch (error) {
      logError(error, 'saveDraft')
      set({
        error: extractErrorMessage(error),
        isLoading: false,
      })
      throw error
    }
  },

  selectMessage: async (messageId: string) => {
    set({ isLoading: true, error: null })

    try {
      const messageData = await api.mail.getMessage(messageId)
      // MessageDto를 Message로 변환
      const selectedMessage: Message = {
        id: messageData.id,
        subject: messageData.subject,
        from: messageData.fromAddress,
        fromName: messageData.fromName,
        fromAddress: messageData.fromAddress,
        to: messageData.toAddresses,
        toAddresses: messageData.toAddresses,
        cc: messageData.ccAddresses,
        ccAddresses: messageData.ccAddresses,
        bcc: messageData.bccAddresses,
        bccAddresses: messageData.bccAddresses,
        body: messageData.bodyText,
        bodyText: messageData.bodyText,
        bodyHtml: messageData.bodyHtml,
        attachments: messageData.attachments,
        hasAttachments: messageData.hasAttachments,
        attachmentIds: messageData.attachmentIds,
        attachmentCount: messageData.attachmentCount,
        isRead: messageData.isRead,
        isStarred: messageData.isStarred,
        receivedAt: messageData.receivedAt || messageData.createdAt || '',
        sentAt: messageData.sentAt,
        mailboxId: messageData.mailboxId,
        size: messageData.sizeBytes,
        sizeBytes: messageData.sizeBytes,
        createdAt: messageData.createdAt,
        updatedAt: messageData.updatedAt,
      }
      set({ selectedMessage, isLoading: false })

      // 읽지 않은 메일인 경우 읽음 처리
      if (!selectedMessage.isRead) {
        await get().markAsRead(messageId)
      }
    } catch (error) {
      logError(error, 'selectMessage')
      set({
        error: extractErrorMessage(error),
        isLoading: false,
      })
    }
  },

  markAsRead: async (messageId: string) => {
    try {
      await api.mail.markAsRead(messageId)

      const messages = get().messages.map((msg) =>
        msg.id === messageId ? { ...msg, isRead: true } : msg
      )

      // 메일함의 읽지 않은 개수를 로컬에서 업데이트
      const message = get().messages.find((m) => m.id === messageId)
      if (message && !message.isRead) {
        const mailboxes = get().mailboxes.map((mailbox) => {
          if (mailbox.id === message.mailboxId) {
            return { ...mailbox, unreadCount: Math.max(0, mailbox.unreadCount - 1) }
          }
          return mailbox
        })
        set({ messages, mailboxes })
      } else {
        set({ messages })
      }
    } catch (error) {
      logError(error, 'markAsRead')
      set({ error: extractErrorMessage(error) })
    }
  },

  markAsUnread: async (messageId: string) => {
    try {
      await api.mail.markAsRead(messageId, false)

      const messages = get().messages.map((msg) =>
        msg.id === messageId ? { ...msg, isRead: false } : msg
      )

      // 메일함의 읽지 않은 개수를 로컬에서 업데이트
      const message = get().messages.find((m) => m.id === messageId)
      if (message && message.isRead) {
        const mailboxes = get().mailboxes.map((mailbox) => {
          if (mailbox.id === message.mailboxId) {
            return { ...mailbox, unreadCount: mailbox.unreadCount + 1 }
          }
          return mailbox
        })
        set({ messages, mailboxes })
      } else {
        set({ messages })
      }
    } catch (error) {
      logError(error, 'markAsUnread')
      set({ error: extractErrorMessage(error) })
    }
  },

  toggleStar: async (messageId: string) => {
    try {
      const message = get().messages.find((m) => m.id === messageId)
      if (!message) return

      await api.mail.toggleStar(messageId, !message.isStarred)

      const messages = get().messages.map((msg) =>
        msg.id === messageId ? { ...msg, isStarred: !msg.isStarred } : msg
      )

      set({ messages })
    } catch (error) {
      logError(error, 'toggleStar')
      set({ error: extractErrorMessage(error) })
    }
  },

  deleteMessage: async (messageId: string) => {
    try {
      await api.mail.deleteMessage(messageId)

      const deletedMessage = get().messages.find((msg) => msg.id === messageId)
      const messages = get().messages.filter((msg) => msg.id !== messageId)

      // 메일함 카운트를 로컬에서 업데이트
      const deletedMessage = get().messages.find((m) => m.id === messageId)
      if (deletedMessage) {
        const mailboxes = get().mailboxes.map((mailbox) => {
          if (mailbox.id === deletedMessage.mailboxId) {
            return {
              ...mailbox,
              messageCount: Math.max(0, mailbox.messageCount - 1),
              totalCount: Math.max(0, mailbox.totalCount - 1),
              unreadCount: deletedMessage.isRead
                ? mailbox.unreadCount
                : Math.max(0, mailbox.unreadCount - 1),
            }
          }
          return mailbox
        })
        set({ messages, mailboxes })
      } else {
        set({ messages })
      }
    } catch (error) {
      logError(error, 'deleteMessage')
      set({ error: extractErrorMessage(error) })
    }
  },

  searchMessages: async (query: string) => {
    set({ isLoading: true, error: null })

    try {
      const responseData = await api.mail.searchMessages(query)
      // MessageDto를 Message로 변환 (검색 결과)
      const messagesData = responseData.content || []
      const messages: Message[] = messagesData.map((msg: MessageDto) => ({
        id: msg.id,
        subject: msg.subject,
        from: msg.fromAddress,
        fromName: msg.fromName,
        fromAddress: msg.fromAddress,
        to: msg.toAddresses,
        toAddresses: msg.toAddresses,
        cc: msg.ccAddresses,
        ccAddresses: msg.ccAddresses,
        bcc: msg.bccAddresses,
        bccAddresses: msg.bccAddresses,
        body: msg.bodyText,
        bodyText: msg.bodyText,
        bodyHtml: msg.bodyHtml,
        attachments: msg.attachments,
        hasAttachments: msg.hasAttachments,
        attachmentIds: msg.attachmentIds,
        attachmentCount: msg.attachmentCount,
        isRead: msg.isRead,
        isStarred: msg.isStarred,
        receivedAt: msg.receivedAt || msg.createdAt || '',
        sentAt: msg.sentAt,
        mailboxId: msg.mailboxId,
        size: msg.sizeBytes,
        sizeBytes: msg.sizeBytes,
        createdAt: msg.createdAt,
        updatedAt: msg.updatedAt,
      }))

      set({
        messages,
        pagination: {
          currentPage: (responseData.number || 0) + 1,
          totalPages: responseData.totalPages || 1,
          totalItems: responseData.totalElements || messages.length,
          itemsPerPage: responseData.size || 20,
        },
        isLoading: false,
      })
    } catch (error) {
      logError(error, 'searchMessages')
      set({
        error: extractErrorMessage(error),
        isLoading: false,
      })
    }
  },

  clearError: () => {
    set({ error: null })
  },
}))
