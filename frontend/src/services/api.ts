import axios, { AxiosInstance } from 'axios'
import { useAuthStore } from '../stores/authStore'
import toast from 'react-hot-toast'
import type { SendMessageRequest, ReplyRequest, ForwardRequest } from '../stores/mailStore'

export interface MockLoginRequest {
  email: string
  name: string
}

// Base API client
const createApiClient = (): AxiosInstance => {
  const client = axios.create({
    baseURL: '/api/v1',  // Vite proxy를 통해 요청 (프론트엔드 포트 사용)
    timeout: 10000,
    headers: {
      'Content-Type': 'application/json',
    },
    withCredentials: true,
  })

  // Request interceptor
  client.interceptors.request.use(
    (config) => {
      // Zustand store에서 토큰 가져오기 (persist 미들웨어가 localStorage와 동기화)
      const authState = useAuthStore.getState()
      const token = authState.token
      
      // 디버깅을 위한 로그
      console.log(`[API Request] ${config.method?.toUpperCase()} ${config.url}`, {
        hasToken: !!token,
        tokenPreview: token ? `${token.substring(0, 20)}...` : null,
        isAuthenticated: authState.isAuthenticated
      })
      
      if (token) {
        config.headers.Authorization = `Bearer ${token}`
      }
      
      return config
    },
    (error) => Promise.reject(error)
  )

  // Response interceptor
  client.interceptors.response.use(
    (response) => response,
    async (error) => {
      const originalRequest = error.config
      const authStore = useAuthStore.getState()

      // /auth 경로는 토큰 갱신 로직을 건너뜀
      if (originalRequest.url?.includes('/auth/')) {
        return Promise.reject(error)
      }

      // 401 에러이고, 재시도하지 않은 경우에만 토큰 갱신 시도
      if (error.response?.status === 401 && !originalRequest._retry) {
        const refreshToken = authStore.refreshToken
        
        if (refreshToken) {
          originalRequest._retry = true
          
          try {
            await authStore.refreshAuth()
            // store에서 새 토큰 가져오기
            const newToken = useAuthStore.getState().token
            if (newToken) {
              originalRequest.headers.Authorization = `Bearer ${newToken}`
              return client(originalRequest)
            }
          } catch (refreshError) {
            console.error('Token refresh failed:', refreshError)
            // 토큰 갱신 실패 시 로그아웃 처리
            if (!originalRequest.url?.includes('/auth/logout')) {
              authStore.logout()
              toast.error('세션이 만료되었습니다. 다시 로그인해주세요.')
            }
            return Promise.reject(refreshError)
          }
        }
      }

      // Global error handling
      if (error.response?.status >= 500) {
        toast.error('서버 오류가 발생했습니다. 잠시 후 다시 시도해주세요.')
      }

      return Promise.reject(error)
    }
  )

  return client
}

export const apiClient = createApiClient()

// Auth API
export const authApi = {
  // OAuth2 Google 로그인 시작
  initiateGoogleLogin: () => {
    // 백엔드로 직접 연결 (OAuth2는 proxy를 통하지 않음)
    window.location.href = 'http://localhost:8082/api/v1/oauth2/authorization/google'
  },
  
  mockLogin: (loginData: MockLoginRequest) =>
    apiClient.post('/auth/mock-login', loginData),
  
  logout: () =>
    apiClient.post('/auth/logout'),
  
  refreshToken: (refreshToken: string) =>
    apiClient.post('/auth/refresh', { refreshToken }),
  
  getMe: () =>
    apiClient.get('/auth/me'),
}

// Mail API
export const mailApi = {
  getMailboxes: () =>
    apiClient.get('/mailboxes'),
  
  getMessages: (params?: { mailboxId?: string; page?: number; size?: number; sortBy?: string; sortDir?: string }) =>
    apiClient.get('/messages', { params }),
  
  getMessage: (messageId: string) =>
    apiClient.get(`/messages/${messageId}`),
  
  sendMessage: (message: SendMessageRequest) =>
    apiClient.post('/messages', {
      subject: message.subject,
      toAddresses: message.to,
      ccAddresses: message.cc || [],
      bccAddresses: message.bcc || [],
      bodyText: message.body,
      bodyHtml: message.bodyHtml || message.body,
      priority: message.priority || 3,
      importance: message.importance || 'NORMAL',
      attachmentIds: message.attachmentIds || [], // MinIO 업로드 완료된 첨부파일 ID 목록
    }),
  
  saveDraft: (message: SendMessageRequest) =>
    apiClient.post('/messages/drafts', {
      subject: message.subject,
      toAddresses: message.to,
      ccAddresses: message.cc || [],
      bccAddresses: message.bcc || [],
      bodyText: message.body,
      bodyHtml: message.bodyHtml || message.body,
      priority: message.priority || 3,
      importance: message.importance || 'NORMAL',
      attachmentIds: message.attachmentIds || [], // MinIO 업로드 완료된 첨부파일 ID 목록
    }),

  replyToMessage: (reply: ReplyRequest) =>
    apiClient.post('/messages/reply', {
      originalMessageId: reply.originalMessageId,
      subject: reply.subject,
      bodyText: reply.bodyText,
      bodyHtml: reply.bodyHtml || reply.bodyText,
      priority: reply.priority || 3,
      importance: reply.importance || 'NORMAL',
    }),

  replyAllToMessage: (reply: ReplyRequest) =>
    apiClient.post('/messages/reply-all', {
      originalMessageId: reply.originalMessageId,
      subject: reply.subject,
      bodyText: reply.bodyText,
      bodyHtml: reply.bodyHtml || reply.bodyText,
      priority: reply.priority || 3,
      importance: reply.importance || 'NORMAL',
    }),

  forwardMessage: (forward: ForwardRequest) =>
    apiClient.post('/messages/forward', {
      originalMessageId: forward.originalMessageId,
      toAddresses: forward.to,
      ccAddresses: forward.cc || [],
      bccAddresses: forward.bcc || [],
      subject: forward.subject,
      bodyText: forward.bodyText,
      bodyHtml: forward.bodyHtml || forward.bodyText,
      priority: forward.priority || 3,
      importance: forward.importance || 'NORMAL',
    }),
  
  markAsRead: (messageId: string, isRead: boolean = true) =>
    apiClient.patch(`/messages/${messageId}/read?isRead=${isRead}`),
  
  toggleStar: (messageId: string, isStarred: boolean) =>
    apiClient.patch(`/messages/${messageId}/star?isStarred=${isStarred}`),
  
  moveMessage: (messageId: string, targetMailboxId: string) =>
    apiClient.patch(`/messages/${messageId}/move?targetMailboxId=${targetMailboxId}`),
  
  deleteMessage: (messageId: string, permanent: boolean = false) =>
    apiClient.delete(`/messages/${messageId}?permanent=${permanent}`),
  
  searchMessages: (keyword: string, params?: { page?: number; size?: number }) =>
    apiClient.get('/messages/search', { params: { keyword, ...params } }),
  
  getUnreadMessages: (params?: { page?: number; size?: number }) =>
    apiClient.get('/messages/unread', { params }),
  
  getStarredMessages: (params?: { page?: number; size?: number }) =>
    apiClient.get('/messages/starred', { params }),
  
  getMessagesWithAttachments: (params?: { page?: number; size?: number }) =>
    apiClient.get('/messages/attachments', { params }),
  
  getUnreadCount: () =>
    apiClient.get('/messages/count/unread'),
}

// User API
export const userApi = {
  getProfile: () =>
    apiClient.get('/users/profile'),
  
  updateProfile: (profile: any) =>
    apiClient.put('/users/profile', profile),
  
  searchUsers: (query: string) =>
    apiClient.get('/users/search', { params: { q: query } }),
}

// Attachment API
export const attachmentApi = {
  uploadAttachment: (file: File, messageId: string) => {
    const formData = new FormData()
    formData.append('file', file)
    formData.append('messageId', messageId)
    
    return apiClient.post('/attachments/upload', formData, {
      headers: {
        'Content-Type': 'multipart/form-data',
      },
    })
  },
  
  getAttachmentsByMessage: (messageId: string) =>
    apiClient.get(`/attachments/message/${messageId}`),
  
  downloadAttachment: (attachmentId: string) =>
    apiClient.get(`/attachments/download/${attachmentId}`, { responseType: 'blob' }),
  
  deleteAttachment: (attachmentId: string) =>
    apiClient.delete(`/attachments/${attachmentId}`),
}

export default apiClient