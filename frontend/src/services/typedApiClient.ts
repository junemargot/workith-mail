/**
 * 타입 안전성이 보장된 API 클라이언트 (Legacy)
 *
 * 이 파일은 새로운 `/services/api` 모듈로 마이그레이션 되었습니다.
 * 하위 호환성을 위해 유지되며, 기존 코드에서 사용되는 API들을 새로운 서비스로 위임합니다.
 *
 * @deprecated 새 코드에서는 `/services/api`의 개별 서비스를 사용해주세요.
 * 
 * 마이그레이션 가이드:
 * - typedAuthApi -> authApiService
 * - typedMailApi -> mailApiService  
 * - typedAttachmentApi -> attachmentApiService
 * - typedUserApi -> userApiService
 */

import { 
  authApiService,
  mailApiService,
  attachmentApiService,
  api,
  ApiResponseHelper
} from './api/index'

// 새로운 타입들을 re-export
export type {
  UserDto,
  MailboxDto,
  MessageDto,
  AttachmentDto,
  SendMessageRequest,
  ReplyRequest,
  ForwardRequest,
  TokenInfo,
  PageRequest,
  PageResponse,
  ApiResponse,
} from './api/index'

// 하위 호환성을 위해 기존 API 헬퍼를 새로운 것으로 위임
export { ApiResponseHelper } from './api/index'

/**
 * 타입 안전성이 보장된 인증 API (Legacy)
 * @deprecated 새로운 authApiService를 사용해주세요
 */
export const typedAuthApi = {
  /** @deprecated authApiService.initiateGoogleLogin() 사용 */
  initiateGoogleLogin: authApiService.initiateGoogleLogin.bind(authApiService),
  
  /** @deprecated authApiService.mockLogin() 사용 */
  mockLogin: authApiService.mockLogin.bind(authApiService),
  
  /** @deprecated authApiService.logout() 사용 */
  logout: authApiService.logout.bind(authApiService),
  
  /** @deprecated authApiService.refreshToken() 사용 */
  refreshToken: authApiService.refreshToken.bind(authApiService),
  
  /** @deprecated authApiService.getMe() 사용 */
  getMe: authApiService.getMe.bind(authApiService),
}

/**
 * 타입 안전성이 보장된 메일 API (Legacy)
 * @deprecated 새로운 mailApiService를 사용해주세요
 */
export const typedMailApi = {
  /** @deprecated mailApiService.getMailboxes() 사용 */
  getMailboxes: mailApiService.getMailboxes.bind(mailApiService),
  
  /** @deprecated mailApiService.getMessages() 사용 */
  getMessages: mailApiService.getMessages.bind(mailApiService),
  
  /** @deprecated mailApiService.getMessage() 사용 */
  getMessage: mailApiService.getMessage.bind(mailApiService),
  
  /** @deprecated mailApiService.sendMessage() 사용 */
  sendMessage: mailApiService.sendMessage.bind(mailApiService),
  
  /** @deprecated mailApiService.saveDraft() 사용 */
  saveDraft: mailApiService.saveDraft.bind(mailApiService),
  
  /** @deprecated mailApiService.replyToMessage() 사용 */
  replyToMessage: mailApiService.replyToMessage.bind(mailApiService),
  
  /** @deprecated mailApiService.replyAllToMessage() 사용 */
  replyAllToMessage: mailApiService.replyAllToMessage.bind(mailApiService),
  
  /** @deprecated mailApiService.forwardMessage() 사용 */
  forwardMessage: mailApiService.forwardMessage.bind(mailApiService),
  
  /** @deprecated mailApiService.markAsRead() 사용 */
  markAsRead: mailApiService.markAsRead.bind(mailApiService),
  
  /** @deprecated mailApiService.toggleStar() 사용 */
  toggleStar: mailApiService.toggleStar.bind(mailApiService),
  
  /** @deprecated mailApiService.moveMessage() 사용 */
  moveMessage: mailApiService.moveMessage.bind(mailApiService),
  
  /** @deprecated mailApiService.deleteMessage() 사용 */
  deleteMessage: mailApiService.deleteMessage.bind(mailApiService),
  
  /** @deprecated mailApiService.searchMessages() 사용 */
  searchMessages: mailApiService.searchMessages.bind(mailApiService),
  
  /** @deprecated mailApiService.getUnreadCount() 사용 */
  getUnreadCount: mailApiService.getUnreadCount.bind(mailApiService),
}

/**
 * 타입 안전성이 보장된 첨부파일 API (Legacy)
 * @deprecated 새로운 attachmentApiService를 사용해주세요
 */
export const typedAttachmentApi = {
  /** @deprecated attachmentApiService.uploadAttachment() 사용 */
  uploadAttachment: attachmentApiService.uploadAttachment.bind(attachmentApiService),
  
  /** @deprecated attachmentApiService.getAttachmentsByMessage() 사용 */
  getAttachmentsByMessage: attachmentApiService.getAttachmentsByMessage.bind(attachmentApiService),
  
  /** @deprecated attachmentApiService.downloadAttachment() 사용 */
  downloadAttachment: attachmentApiService.downloadAttachment.bind(attachmentApiService),
  
  /** @deprecated attachmentApiService.downloadFile() 사용 */
  downloadFile: attachmentApiService.downloadFile.bind(attachmentApiService),
  
  /** @deprecated attachmentApiService.deleteAttachment() 사용 */
  deleteAttachment: attachmentApiService.deleteAttachment.bind(attachmentApiService),
}

/**
 * 타입 안전성이 보장된 사용자 API (Legacy)
 * @deprecated 새로운 API 서비스를 사용해주세요
 */
export const typedUserApi = {
  /** @deprecated authApiService.getCurrentUser() 사용 */
  getProfile: authApiService.getCurrentUser.bind(authApiService),
  
  /** @deprecated 해당 기능을 지원하는 새로운 API 서비스 사용 */
  updateProfile: async (_profile: Partial<any>): Promise<any> => {
    // TODO: 사용자 프로필 업데이트 API가 구현되면 연결
    throw new Error('사용자 프로필 업데이트 기능은 아직 구현되지 않았습니다.')
  },
  
  /** @deprecated 해당 기능을 지원하는 새로운 API 서비스 사용 */
  searchUsers: async (_query: string): Promise<any[]> => {
    // TODO: 사용자 검색 API가 구현되면 연결
    throw new Error('사용자 검색 기능은 아직 구현되지 않았습니다.')
  },
}

/**
 * 통합 타입 안전 API 클라이언트 (Legacy)
 * @deprecated 새로운 api 객체를 사용해주세요: `import { api } from '@/services/api'`
 * 
 * 모든 API를 하나의 객체로 통합하여 사용 편의성을 제공합니다.
 */
export const typedApi = {
  /** @deprecated api.auth 사용 */
  auth: typedAuthApi,
  /** @deprecated api.mail 사용 */
  mail: typedMailApi,
  /** @deprecated api.attachment 사용 */
  attachment: typedAttachmentApi,
  /** @deprecated api 객체에서 해당 서비스 사용 */
  user: typedUserApi,
  /** @deprecated api.helper 사용 */
  helper: ApiResponseHelper,
}

/** @deprecated import { api } from '@/services/api' 사용 */
export default api
