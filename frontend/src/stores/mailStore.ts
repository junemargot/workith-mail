import { create } from 'zustand'
import { mailApi } from '../services/api'

export interface Message {
  id: string
  subject: string
  from: string
  fromName?: string
  fromAddress?: string
  to: string[]
  cc?: string[]
  bcc?: string[]
  body: string
  bodyText?: string
  attachments?: Attachment[]
  hasAttachments?: boolean  // Backend compatibility
  attachmentIds?: string[]  // Backend compatibility
  attachmentCount?: number  // Backend compatibility
  isRead: boolean
  isStarred: boolean
  receivedAt: string
  sentAt?: string
  mailboxId: string
  size?: number
}

export interface Attachment {
  id: string
  filename?: string  // Legacy support
  displayName?: string  // New field from backend
  size?: number  // Legacy support  
  formattedSize?: string  // New field from backend
  mimeType?: string  // Legacy support
  contentType?: string  // New field from backend
  downloadUrl?: string
  fileType?: string
  createdAt?: string
  isInline?: boolean
}

export interface Mailbox {
  id: string
  name: string
  type: 'INBOX' | 'SENT' | 'DRAFTS' | 'TRASH' | 'CUSTOM'
  messageCount: number
  unreadCount: number
}

export interface SendMessageRequest {
  to: string[]
  cc?: string[]
  bcc?: string[]
  subject: string
  body: string
  bodyHtml?: string
  priority?: number
  importance?: 'LOW' | 'NORMAL' | 'HIGH'
  attachments?: File[]
  attachmentIds?: string[] // MinIO 업로드 완료된 첨부파일 ID 목록
}

export interface ReplyRequest {
  originalMessageId: string
  subject: string
  bodyText: string
  bodyHtml?: string
  priority?: number
  importance?: 'LOW' | 'NORMAL' | 'HIGH'
}

export interface ForwardRequest {
  originalMessageId: string
  to: string[]
  cc?: string[]
  bcc?: string[]
  subject: string
  bodyText: string
  bodyHtml?: string
  priority?: number
  importance?: 'LOW' | 'NORMAL' | 'HIGH'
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
    itemsPerPage: 20
  },

  // Actions
  fetchMailboxes: async () => {
    set({ isLoading: true, error: null })
    
    try {
      const response = await mailApi.getMailboxes()
      const mailboxes = response.data.data || response.data
      set({ 
        mailboxes,
        isLoading: false 
      })
    } catch (error: any) {
      set({ 
        error: error.response?.data?.message || '메일함을 불러오는데 실패했습니다.',
        isLoading: false 
      })
    }
  },

  fetchMessages: async (mailboxId: string, page = 1) => {
    set({ isLoading: true, error: null, currentMailbox: mailboxId })
    
    try {
      // 프론트엔드는 1부터 시작하지만 백엔드는 0부터 시작
      const response = await mailApi.getMessages({ mailboxId, page: page - 1, size: 20 })
      const responseData = response.data.data || response.data
      
      set({
        messages: responseData.content || responseData,
        pagination: {
          currentPage: (responseData.number || 0) + 1,
          totalPages: responseData.totalPages || 1,
          totalItems: responseData.totalElements || responseData.length || 0,
          itemsPerPage: responseData.size || 20
        },
        isLoading: false
      })
    } catch (error: any) {
      set({
        error: error.response?.data?.message || '메일을 불러오는데 실패했습니다.',
        isLoading: false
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
        isLoading: false
      })
      return
    }
    
    await get().fetchMessages(mailbox.id, page)
  },

  getMailboxByType: (type: string) => {
    const mailboxes = get().mailboxes
    
    // URL 타입(소문자)을 백엔드 타입(대문자)으로 매핑
    const typeMap: { [key: string]: string } = {
      'inbox': 'INBOX',
      'sent': 'SENT', 
      'drafts': 'DRAFTS',
      'trash': 'TRASH'
    }
    
    const mappedType = typeMap[type.toLowerCase()]
    if (!mappedType) return null
    
    return mailboxes.find(mailbox => mailbox.type === mappedType) || null
  },

  sendMessage: async (message: SendMessageRequest) => {
    set({ isLoading: true, error: null })
    
    try {
      await mailApi.sendMessage(message)
      set({ isLoading: false })
    } catch (error: any) {
      set({
        error: error.response?.data?.message || '메일 전송에 실패했습니다.',
        isLoading: false
      })
      throw error
    }
  },

  replyToMessage: async (reply: ReplyRequest) => {
    set({ isLoading: true, error: null })
    
    try {
      await mailApi.replyToMessage(reply)
      set({ isLoading: false })
    } catch (error: any) {
      set({
        error: error.response?.data?.message || '답장 전송에 실패했습니다.',
        isLoading: false
      })
      throw error
    }
  },

  replyAllToMessage: async (reply: ReplyRequest) => {
    set({ isLoading: true, error: null })
    
    try {
      await mailApi.replyAllToMessage(reply)
      set({ isLoading: false })
    } catch (error: any) {
      set({
        error: error.response?.data?.message || '전체 답장 전송에 실패했습니다.',
        isLoading: false
      })
      throw error
    }
  },

  forwardMessage: async (forward: ForwardRequest) => {
    set({ isLoading: true, error: null })
    
    try {
      await mailApi.forwardMessage(forward)
      set({ isLoading: false })
    } catch (error: any) {
      set({
        error: error.response?.data?.message || '메일 전달에 실패했습니다.',
        isLoading: false
      })
      throw error
    }
  },

  saveDraft: async (message: SendMessageRequest) => {
    set({ isLoading: true, error: null })
    
    try {
      await mailApi.saveDraft(message)
      set({ isLoading: false })
    } catch (error: any) {
      set({
        error: error.response?.data?.message || '임시저장에 실패했습니다.',
        isLoading: false
      })
      throw error
    }
  },

  selectMessage: async (messageId: string) => {
    const message = get().messages.find(m => m.id === messageId)
    if (!message) return
    
    try {
      const response = await mailApi.getMessage(messageId)
      const messageData = response.data.data || response.data
      set({ selectedMessage: messageData })
      
      // 읽지 않은 메일인 경우 읽음 처리
      if (!message.isRead) {
        await get().markAsRead(messageId)
      }
    } catch (error: any) {
      set({ error: error.response?.data?.message || '메일을 불러오는데 실패했습니다.' })
    }
  },

  markAsRead: async (messageId: string) => {
    try {
      await mailApi.markAsRead(messageId)
      
      const messages = get().messages.map(msg =>
        msg.id === messageId ? { ...msg, isRead: true } : msg
      )
      
      set({ messages })
      
      // 메일함의 읽지 않은 개수 업데이트
      get().fetchMailboxes()
    } catch (error: any) {
      set({ error: error.response?.data?.message || '읽음 처리에 실패했습니다.' })
    }
  },

  markAsUnread: async (messageId: string) => {
    try {
      await mailApi.markAsRead(messageId, false)
      
      const messages = get().messages.map(msg =>
        msg.id === messageId ? { ...msg, isRead: false } : msg
      )
      
      set({ messages })
      get().fetchMailboxes()
    } catch (error: any) {
      set({ error: error.response?.data?.message || '읽지 않음 처리에 실패했습니다.' })
    }
  },

  toggleStar: async (messageId: string) => {
    try {
      const message = get().messages.find(m => m.id === messageId)
      if (!message) return
      
      await mailApi.toggleStar(messageId, !message.isStarred)
      
      const messages = get().messages.map(msg =>
        msg.id === messageId ? { ...msg, isStarred: !msg.isStarred } : msg
      )
      
      set({ messages })
    } catch (error: any) {
      set({ error: error.response?.data?.message || '즐겨찾기 처리에 실패했습니다.' })
    }
  },

  deleteMessage: async (messageId: string) => {
    try {
      await mailApi.deleteMessage(messageId)
      
      const messages = get().messages.filter(msg => msg.id !== messageId)
      set({ messages })
      
      get().fetchMailboxes()
    } catch (error: any) {
      set({ error: error.response?.data?.message || '메일 삭제에 실패했습니다.' })
    }
  },

  searchMessages: async (query: string) => {
    set({ isLoading: true, error: null })
    
    try {
      const response = await mailApi.searchMessages(query)
      const responseData = response.data.data || response.data
      set({
        messages: responseData.content || responseData,
        pagination: {
          currentPage: (responseData.number || 0) + 1,
          totalPages: responseData.totalPages || 1,
          totalItems: responseData.totalElements || responseData.length || 0,
          itemsPerPage: responseData.size || 20
        },
        isLoading: false
      })
    } catch (error: any) {
      set({
        error: error.response?.data?.message || '검색에 실패했습니다.',
        isLoading: false
      })
    }
  },

  clearError: () => {
    set({ error: null })
  }
}))