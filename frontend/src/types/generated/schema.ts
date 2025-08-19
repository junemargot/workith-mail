/**
 * 자동 생성된 OpenAPI 스키마 타입 정의
 * @generated 이 파일은 openapi-typescript로 자동 생성됩니다.
 */

// Re-export types from models for compatibility
export * from './models'

/**
 * OpenAPI 스키마 정의
 */
export interface paths {
  '/api/v1/auth/me': {
    get: operations['getCurrentUser']
  }
  '/api/v1/auth/logout': {
    post: operations['logout']
  }
  '/api/v1/mailboxes': {
    get: operations['getMailboxes']
  }
  '/api/v1/messages': {
    get: operations['getMessages']
    post: operations['sendMessage']
  }
  '/api/v1/messages/{messageId}': {
    get: operations['getMessage']
    delete: operations['deleteMessage']
  }
  '/api/v1/messages/{messageId}/read': {
    patch: operations['markAsRead']
  }
  '/api/v1/messages/{messageId}/star': {
    patch: operations['toggleStar']
  }
  '/api/v1/attachments/upload': {
    post: operations['uploadAttachment']
  }
  '/api/v1/attachments/{attachmentId}/download': {
    get: operations['downloadAttachment']
  }
}

export interface operations {
  getCurrentUser: {
    responses: {
      200: {
        content: {
          'application/json': {
            success: boolean
            data: UserDto
            message?: string
            timestamp: string
          }
        }
      }
    }
  }
  logout: {
    responses: {
      200: {
        content: {
          'application/json': {
            success: boolean
            message?: string
            timestamp: string
          }
        }
      }
    }
  }
  getMailboxes: {
    responses: {
      200: {
        content: {
          'application/json': {
            success: boolean
            data: MailboxDto[]
            message?: string
            timestamp: string
          }
        }
      }
    }
  }
  getMessages: {
    parameters: {
      query?: {
        mailboxId?: string
        page?: number
        size?: number
        sortBy?: string
        sortDir?: string
      }
    }
    responses: {
      200: {
        content: {
          'application/json': {
            success: boolean
            data: PageResponse<MessageDto>
            message?: string
            timestamp: string
          }
        }
      }
    }
  }
  getMessage: {
    parameters: {
      path: {
        messageId: string
      }
    }
    responses: {
      200: {
        content: {
          'application/json': {
            success: boolean
            data: MessageDto
            message?: string
            timestamp: string
          }
        }
      }
    }
  }
  sendMessage: {
    requestBody: {
      content: {
        'application/json': SendMessageRequest
      }
    }
    responses: {
      200: {
        content: {
          'application/json': {
            success: boolean
            data: MessageDto
            message?: string
            timestamp: string
          }
        }
      }
    }
  }
  deleteMessage: {
    parameters: {
      path: {
        messageId: string
      }
      query?: {
        permanent?: boolean
      }
    }
    responses: {
      200: {
        content: {
          'application/json': {
            success: boolean
            message?: string
            timestamp: string
          }
        }
      }
    }
  }
  markAsRead: {
    parameters: {
      path: {
        messageId: string
      }
      query?: {
        isRead?: boolean
      }
    }
    responses: {
      200: {
        content: {
          'application/json': {
            success: boolean
            message?: string
            timestamp: string
          }
        }
      }
    }
  }
  toggleStar: {
    parameters: {
      path: {
        messageId: string
      }
      query?: {
        isStarred?: boolean
      }
    }
    responses: {
      200: {
        content: {
          'application/json': {
            success: boolean
            message?: string
            timestamp: string
          }
        }
      }
    }
  }
  uploadAttachment: {
    requestBody: {
      content: {
        'multipart/form-data': {
          file: File
          messageId?: string
        }
      }
    }
    responses: {
      200: {
        content: {
          'application/json': {
            success: boolean
            data: AttachmentDto
            message?: string
            timestamp: string
          }
        }
      }
    }
  }
  downloadAttachment: {
    parameters: {
      path: {
        attachmentId: string
      }
    }
    responses: {
      200: {
        content: {
          'application/octet-stream': Blob
        }
      }
    }
  }
}

// Import types from models
import type {
  AttachmentDto,
  MailboxDto,
  MessageDto,
  // ReplyRequest, // 현재 사용되지 않음
  // ForwardRequest, // 현재 사용되지 않음
  PageResponse, 
  SendMessageRequest,
  UserDto
} from './models'