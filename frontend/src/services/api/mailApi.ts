/**
 * 타입 안전성이 보장된 메일 API 서비스
 * 
 * OpenAPI 스펙에서 자동 생성된 타입들을 사용하여
 * 완전한 타입 안전성을 제공하는 메일 관련 API 클라이언트입니다.
 * 
 * 지원하는 기능:
 * - 메일박스 관리 (받은편지함, 보낸편지함, 휴지통 등)
 * - 메시지 조회, 전송, 답장, 전달
 * - 메시지 상태 관리 (읽음/안읽음, 중요 표시)
 * - 메시지 검색 및 필터링
 * - 페이지네이션 지원
 */

import type { PageRequest, PageResponse } from '@/types/generated/common'
import type {
  MailboxDto,
  MessageDto,
  SendMessageRequest,
  ReplyRequest,
  ForwardRequest,
} from '@/types/generated/models'
import { TypedApiClient, type MessageQueryParams, type SearchParams } from './index'

/**
 * 메시지 이동 요청 타입
 */
export interface MoveMessageRequest {
  targetMailboxId: string
}

/**
 * 메시지 읽음 상태 변경 요청 타입
 */
export interface MarkAsReadRequest {
  isRead: boolean
}

/**
 * 메시지 중요 표시 요청 타입
 */
export interface ToggleStarRequest {
  isStarred: boolean
}

/**
 * 메시지 삭제 옵션
 */
export interface DeleteMessageOptions {
  /** 영구 삭제 여부 (기본값: false - 휴지통으로 이동) */
  permanent?: boolean
}

/**
 * 읽지 않은 메시지 수 응답 타입
 */
export interface UnreadCountResponse {
  count: number
}

/**
 * 메일 API 서비스 클래스
 * OpenAPI operations를 기반으로 한 타입 안전한 메일 API 제공
 */
class MailApiService {
  // ==================== 메일박스 관리 ====================

  /**
   * 사용자의 모든 메일박스 목록을 조회합니다.
   * 받은편지함, 보낸편지함, 휴지통, 사용자 정의 폴더 등을 포함합니다.
   * 
   * @returns Promise<MailboxDto[]> 메일박스 목록
   * 
   * @example
   * ```typescript
   * const mailboxes = await mailApiService.getMailboxes()
   * const inbox = mailboxes.find(m => m.type === 'INBOX')
   * console.log(`받은편지함 안읽음: ${inbox?.unreadCount}`)
   * ```
   */
  async getMailboxes(): Promise<MailboxDto[]> {
    // operations['getMailboxes']와 일치하는 응답 타입 사용
    return TypedApiClient.get<MailboxDto[]>('/mailboxes')
  }

  // ==================== 메시지 조회 ====================

  /**
   * 메시지 목록을 페이지네이션으로 조회합니다.
   * 메일박스, 정렬, 필터링 조건을 지원합니다.
   * 
   * @param params 조회 조건 및 페이지네이션 파라미터
   * @returns Promise<PageResponse<MessageDto>> 페이지네이션된 메시지 목록
   * 
   * @example
   * ```typescript
   * // 받은편지함의 첫 번째 페이지 조회
   * const messages = await mailApiService.getMessages({
   *   mailboxId: 'inbox-id',
   *   page: 0,
   *   size: 20,
   *   sortBy: 'receivedAt',
   *   sortDir: 'desc'
   * })
   * ```
   */
  async getMessages(params?: MessageQueryParams): Promise<PageResponse<MessageDto>> {
    // operations['getMessages']와 일치하는 파라미터 및 응답 타입 사용
    return TypedApiClient.getPage<MessageDto>('/messages', { params })
  }

  /**
   * 특정 메시지의 상세 정보를 조회합니다.
   * 첨부파일 정보도 함께 반환됩니다.
   * 
   * @param messageId 메시지 ID
   * @returns Promise<MessageDto> 메시지 상세 정보
   * 
   * @example
   * ```typescript
   * const message = await mailApiService.getMessage('message-uuid')
   * console.log(message.subject, message.bodyHtml)
   * ```
   */
  async getMessage(messageId: string): Promise<MessageDto> {
    // operations['getMessage']와 일치하는 파라미터 및 응답 타입 사용
    return TypedApiClient.get<MessageDto>(`/messages/${messageId}`)
  }

  // ==================== 메시지 전송 ====================

  /**
   * 새 메시지를 전송합니다.
   * 수신자, 제목, 본문, 첨부파일 등을 포함할 수 있습니다.
   * 
   * @param message 전송할 메시지 정보
   * @returns Promise<MessageDto> 전송된 메시지 정보
   * 
   * @example
   * ```typescript
   * const sentMessage = await mailApiService.sendMessage({
   *   subject: '안녕하세요',
   *   toAddresses: ['user@example.com'],
   *   bodyText: '메시지 내용입니다.',
   *   bodyHtml: '<p>메시지 내용입니다.</p>',
   *   attachmentIds: ['attachment-uuid']
   * })
   * ```
   */
  async sendMessage(message: SendMessageRequest): Promise<MessageDto> {
    // operations['sendMessage']와 일치하는 요청 및 응답 타입 사용
    const requestBody: SendMessageRequest = {
      subject: message.subject,
      toAddresses: message.toAddresses,
      ccAddresses: message.ccAddresses || [],
      bccAddresses: message.bccAddresses || [],
      replyTo: message.replyTo,
      bodyText: message.bodyText,
      bodyHtml: message.bodyHtml || message.bodyText,
      priority: message.priority || 3,
      importance: message.importance || 'NORMAL',
      labels: message.labels || [],
      attachmentIds: message.attachmentIds || [],
    }

    return TypedApiClient.post<MessageDto, SendMessageRequest>('/messages', requestBody)
  }

  /**
   * 임시저장(초안)을 저장합니다.
   * 작성 중인 메시지를 나중에 계속 편집할 수 있도록 저장합니다.
   * 
   * @param message 저장할 메시지 정보
   * @returns Promise<MessageDto> 저장된 초안 정보
   */
  async saveDraft(message: SendMessageRequest): Promise<MessageDto> {
    const requestBody: SendMessageRequest = {
      subject: message.subject,
      toAddresses: message.toAddresses,
      ccAddresses: message.ccAddresses || [],
      bccAddresses: message.bccAddresses || [],
      replyTo: message.replyTo,
      bodyText: message.bodyText,
      bodyHtml: message.bodyHtml || message.bodyText,
      priority: message.priority || 3,
      importance: message.importance || 'NORMAL',
      labels: message.labels || [],
      attachmentIds: message.attachmentIds || [],
    }

    return TypedApiClient.post<MessageDto, SendMessageRequest>('/messages/drafts', requestBody)
  }

  // ==================== 답장 및 전달 ====================

  /**
   * 메시지에 답장합니다.
   * 원본 메시지의 발신자에게만 답장을 보냅니다.
   * 
   * @param reply 답장 정보
   * @returns Promise<MessageDto> 답장 메시지 정보
   */
  async replyToMessage(reply: ReplyRequest): Promise<MessageDto> {
    const requestBody: ReplyRequest = {
      originalMessageId: reply.originalMessageId,
      subject: reply.subject,
      bodyText: reply.bodyText,
      bodyHtml: reply.bodyHtml || reply.bodyText,
      priority: reply.priority || 3,
      importance: reply.importance || 'NORMAL',
      labels: reply.labels || [],
      attachmentIds: reply.attachmentIds || [],
    }

    return TypedApiClient.post<MessageDto, ReplyRequest>('/messages/reply', requestBody)
  }

  /**
   * 메시지에 전체 답장합니다.
   * 원본 메시지의 모든 수신자에게 답장을 보냅니다.
   * 
   * @param reply 답장 정보
   * @returns Promise<MessageDto> 답장 메시지 정보
   */
  async replyAllToMessage(reply: ReplyRequest): Promise<MessageDto> {
    const requestBody: ReplyRequest = {
      originalMessageId: reply.originalMessageId,
      subject: reply.subject,
      bodyText: reply.bodyText,
      bodyHtml: reply.bodyHtml || reply.bodyText,
      priority: reply.priority || 3,
      importance: reply.importance || 'NORMAL',
      labels: reply.labels || [],
      attachmentIds: reply.attachmentIds || [],
    }

    return TypedApiClient.post<MessageDto, ReplyRequest>('/messages/reply-all', requestBody)
  }

  /**
   * 메시지를 전달합니다.
   * 원본 메시지를 새로운 수신자에게 전달합니다.
   * 
   * @param forward 전달 정보
   * @returns Promise<MessageDto> 전달 메시지 정보
   */
  async forwardMessage(forward: ForwardRequest): Promise<MessageDto> {
    const requestBody: ForwardRequest = {
      originalMessageId: forward.originalMessageId,
      toAddresses: forward.toAddresses,
      ccAddresses: forward.ccAddresses || [],
      bccAddresses: forward.bccAddresses || [],
      subject: forward.subject,
      bodyText: forward.bodyText,
      bodyHtml: forward.bodyHtml || forward.bodyText,
      priority: forward.priority || 3,
      importance: forward.importance || 'NORMAL',
      labels: forward.labels || [],
      attachmentIds: forward.attachmentIds || [],
    }

    return TypedApiClient.post<MessageDto, ForwardRequest>('/messages/forward', requestBody)
  }

  // ==================== 메시지 상태 관리 ====================

  /**
   * 메시지의 읽음 상태를 변경합니다.
   * 
   * @param messageId 메시지 ID
   * @param isRead 읽음 여부 (기본값: true)
   * @returns Promise<void>
   * 
   * @example
   * ```typescript
   * // 메시지를 읽음으로 표시
   * await mailApiService.markAsRead('message-uuid', true)
   * 
   * // 메시지를 안읽음으로 표시
   * await mailApiService.markAsRead('message-uuid', false)
   * ```
   */
  async markAsRead(messageId: string, isRead: boolean = true): Promise<void> {
    // operations['markAsRead']와 일치하는 파라미터 사용
    return TypedApiClient.patch<void>(`/messages/${messageId}/read`, undefined, {
      params: { isRead }
    })
  }

  /**
   * 메시지의 중요 표시를 토글합니다.
   * 
   * @param messageId 메시지 ID
   * @param isStarred 중요 표시 여부
   * @returns Promise<void>
   * 
   * @example
   * ```typescript
   * // 메시지에 중요 표시 추가
   * await mailApiService.toggleStar('message-uuid', true)
   * 
   * // 메시지의 중요 표시 제거
   * await mailApiService.toggleStar('message-uuid', false)
   * ```
   */
  async toggleStar(messageId: string, isStarred: boolean): Promise<void> {
    // operations['toggleStar']와 일치하는 파라미터 사용
    return TypedApiClient.patch<void>(`/messages/${messageId}/star`, undefined, {
      params: { isStarred }
    })
  }

  /**
   * 메시지를 다른 메일박스로 이동합니다.
   * 
   * @param messageId 메시지 ID
   * @param targetMailboxId 대상 메일박스 ID
   * @returns Promise<void>
   */
  async moveMessage(messageId: string, targetMailboxId: string): Promise<void> {
    return TypedApiClient.patch<void>(`/messages/${messageId}/move`, undefined, {
      params: { targetMailboxId }
    })
  }

  /**
   * 메시지를 삭제합니다.
   * 
   * @param messageId 메시지 ID
   * @param options 삭제 옵션
   * @returns Promise<void>
   * 
   * @example
   * ```typescript
   * // 휴지통으로 이동 (소프트 삭제)
   * await mailApiService.deleteMessage('message-uuid')
   * 
   * // 영구 삭제
   * await mailApiService.deleteMessage('message-uuid', { permanent: true })
   * ```
   */
  async deleteMessage(messageId: string, options: DeleteMessageOptions = {}): Promise<void> {
    // operations['deleteMessage']와 일치하는 파라미터 사용
    return TypedApiClient.delete(`/messages/${messageId}`, {
      params: { permanent: options.permanent || false }
    })
  }

  // ==================== 검색 및 필터링 ====================

  /**
   * 메시지를 검색합니다.
   * 제목, 본문, 발신자 등에서 키워드를 검색합니다.
   * 
   * @param keyword 검색 키워드
   * @param params 페이지네이션 파라미터
   * @returns Promise<PageResponse<MessageDto>> 검색된 메시지 목록
   * 
   * @example
   * ```typescript
   * const results = await mailApiService.searchMessages('프로젝트', {
   *   page: 0,
   *   size: 20
   * })
   * console.log(`검색 결과: ${results.totalElements}건`)
   * ```
   */
  async searchMessages(keyword: string, params?: PageRequest): Promise<PageResponse<MessageDto>> {
    const searchParams: SearchParams = { keyword, ...params }
    return TypedApiClient.getPage<MessageDto>('/messages/search', {
      params: searchParams
    })
  }

  /**
   * 읽지 않은 메시지 목록을 조회합니다.
   * 
   * @param params 페이지네이션 파라미터
   * @returns Promise<PageResponse<MessageDto>> 읽지 않은 메시지 목록
   */
  async getUnreadMessages(params?: PageRequest): Promise<PageResponse<MessageDto>> {
    return TypedApiClient.getPage<MessageDto>('/messages/unread', { params })
  }

  /**
   * 중요 표시된 메시지 목록을 조회합니다.
   * 
   * @param params 페이지네이션 파라미터
   * @returns Promise<PageResponse<MessageDto>> 중요 표시된 메시지 목록
   */
  async getStarredMessages(params?: PageRequest): Promise<PageResponse<MessageDto>> {
    return TypedApiClient.getPage<MessageDto>('/messages/starred', { params })
  }

  /**
   * 첨부파일이 있는 메시지 목록을 조회합니다.
   * 
   * @param params 페이지네이션 파라미터
   * @returns Promise<PageResponse<MessageDto>> 첨부파일이 있는 메시지 목록
   */
  async getMessagesWithAttachments(params?: PageRequest): Promise<PageResponse<MessageDto>> {
    return TypedApiClient.getPage<MessageDto>('/messages/attachments', { params })
  }

  // ==================== 통계 ====================

  /**
   * 읽지 않은 메시지 개수를 조회합니다.
   * 대시보드나 메뉴에서 안읽음 수를 표시할 때 사용합니다.
   * 
   * @returns Promise<number> 읽지 않은 메시지 개수
   * 
   * @example
   * ```typescript
   * const unreadCount = await mailApiService.getUnreadCount()
   * console.log(`안읽음 메시지: ${unreadCount}건`)
   * ```
   */
  async getUnreadCount(): Promise<number> {
    // 백엔드에서 직접 number를 반환하므로 ApiResponse<number> 타입 사용
    return TypedApiClient.get<number>('/messages/count/unread')
  }

  // ==================== 유틸리티 메서드 ====================

  /**
   * 메시지가 읽지 않은 상태인지 확인합니다.
   * 
   * @param message 메시지 객체
   * @returns boolean 읽지 않은 상태 여부
   */
  isUnread(message: MessageDto): boolean {
    return !message.isRead
  }

  /**
   * 메시지가 중요 표시되어 있는지 확인합니다.
   * 
   * @param message 메시지 객체
   * @returns boolean 중요 표시 여부
   */
  isStarred(message: MessageDto): boolean {
    return message.isStarred
  }

  /**
   * 메시지에 첨부파일이 있는지 확인합니다.
   * 
   * @param message 메시지 객체
   * @returns boolean 첨부파일 존재 여부
   */
  hasAttachments(message: MessageDto): boolean {
    return message.hasAttachments === true || (message.attachmentCount || 0) > 0
  }

  /**
   * 메시지의 크기를 사람이 읽기 쉬운 형태로 포맷합니다.
   * 
   * @param sizeBytes 바이트 크기
   * @returns string 포맷된 크기 (예: "1.2 MB")
   */
  formatMessageSize(sizeBytes?: number): string {
    if (!sizeBytes) return '0 B'

    const units = ['B', 'KB', 'MB', 'GB']
    let size = sizeBytes
    let unitIndex = 0

    while (size >= 1024 && unitIndex < units.length - 1) {
      size /= 1024
      unitIndex++
    }

    return `${size.toFixed(1)} ${units[unitIndex]}`
  }
}

/**
 * 메일 API 서비스 인스턴스
 * 애플리케이션 전체에서 사용할 수 있는 싱글톤 인스턴스
 */
export const mailApiService = new MailApiService()

/**
 * 기본 내보내기 (하위 호환성을 위해 유지)
 */
export default mailApiService

/**
 * 타입 내보내기 (중복 export 제거)
 */