# REST API 문서

## 문서 정보

- **작성일**: 2024-08-14
- **버전**: 1.0
- **API 버전**: v1
- **베이스 URL**: https://api.workith-mail.com/v1

## 1. API 개요

### 1.1 인증 방식

모든 API 호출은 JWT 토큰을 통한 Bearer 인증을 사용합니다.

```http
Authorization: Bearer <jwt_token>
Content-Type: application/json
```

### 1.2 응답 형식

모든 API 응답은 JSON 형식이며, 다음과 같은 공통 구조를 가집니다:

```json
{
  "success": true,
  "data": {},
  "message": "요청이 성공적으로 처리되었습니다",
  "timestamp": "2024-08-14T10:30:00Z",
  "requestId": "req-123456789"
}
```

### 1.3 에러 응답 형식

```json
{
  "success": false,
  "error": {
    "code": "INVALID_REQUEST",
    "message": "잘못된 요청입니다",
    "details": []
  },
  "timestamp": "2024-08-14T10:30:00Z",
  "requestId": "req-123456789"
}
```

### 1.4 HTTP 상태 코드

| 코드 | 설명                               |
| ---- | ---------------------------------- |
| 200  | OK - 요청 성공                     |
| 201  | Created - 리소스 생성 성공         |
| 400  | Bad Request - 잘못된 요청          |
| 401  | Unauthorized - 인증 실패           |
| 403  | Forbidden - 권한 없음              |
| 404  | Not Found - 리소스 없음            |
| 429  | Too Many Requests - 요청 제한 초과 |
| 500  | Internal Server Error - 서버 오류  |

## 2. 인증 API

### 2.1 로그인

SSO 토큰을 통한 로그인 및 JWT 토큰 발급

```http
POST /auth/login
```

**Request Body:**

```json
{
  "ssoToken": "sso_token_value",
  "clientId": "web-app",
  "redirectUrl": "https://mail.workith.com/dashboard"
}
```

**Response:**

```json
{
  "success": true,
  "data": {
    "accessToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
    "refreshToken": "refresh_token_value",
    "expiresIn": 28800,
    "user": {
      "id": "550e8400-e29b-41d4-a716-446655440000",
      "employeeId": "E123456",
      "name": "홍길동",
      "email": "hong@workith.com",
      "department": "개발팀",
      "position": "선임개발자",
      "permissions": ["MAIL_SEND", "MAIL_RECEIVE", "FILE_UPLOAD"]
    }
  }
}
```

### 2.2 토큰 갱신

만료된 JWT 토큰 갱신

```http
POST /auth/refresh
```

**Request Body:**

```json
{
  "refreshToken": "refresh_token_value"
}
```

**Response:**

```json
{
  "success": true,
  "data": {
    "accessToken": "new_jwt_token",
    "refreshToken": "new_refresh_token",
    "expiresIn": 28800
  }
}
```

### 2.3 로그아웃

현재 세션 종료

```http
POST /auth/logout
```

**Response:**

```json
{
  "success": true,
  "message": "로그아웃되었습니다"
}
```

### 2.4 토큰 검증

JWT 토큰 유효성 검증

```http
GET /auth/validate
```

**Response:**

```json
{
  "success": true,
  "data": {
    "valid": true,
    "user": {
      "id": "550e8400-e29b-41d4-a716-446655440000",
      "employeeId": "E123456",
      "name": "홍길동"
    }
  }
}
```

## 3. 사용자 관리 API

### 3.1 사용자 검색

다양한 조건으로 사용자 검색

```http
GET /users/search
```

**Query Parameters:**

- `q` (string): 검색어 (이름, 사번, 이메일)
- `department` (string): 부서명
- `position` (string): 직급
- `status` (string): 상태 (active, inactive)
- `page` (integer): 페이지 번호 (기본값: 0)
- `size` (integer): 페이지 크기 (기본값: 20)

**Example Request:**

```http
GET /users/search?q=홍길동&department=개발팀&page=0&size=10
```

**Response:**

```json
{
  "success": true,
  "data": {
    "content": [
      {
        "id": "550e8400-e29b-41d4-a716-446655440000",
        "employeeId": "E123456",
        "name": "홍길동",
        "email": "hong@workith.com",
        "department": {
          "id": "dept-001",
          "name": "개발팀",
          "parentName": "IT본부"
        },
        "position": "선임개발자",
        "phoneNumber": "010-1234-5678",
        "status": "active"
      }
    ],
    "totalElements": 1,
    "totalPages": 1,
    "size": 10,
    "number": 0
  }
}
```

### 3.2 사용자 상세 정보 조회

특정 사용자의 상세 정보 조회

```http
GET /users/{userId}
```

**Path Parameters:**

- `userId` (string): 사용자 ID

**Response:**

```json
{
  "success": true,
  "data": {
    "id": "550e8400-e29b-41d4-a716-446655440000",
    "employeeId": "E123456",
    "name": "홍길동",
    "email": "hong@workith.com",
    "department": {
      "id": "dept-001",
      "name": "개발팀",
      "path": "현대해상 > IT본부 > 개발팀"
    },
    "position": "선임개발자",
    "phoneNumber": "010-1234-5678",
    "extensionNumber": "1234",
    "profileImage": "https://cdn.workith.com/profiles/hong.jpg",
    "status": "active",
    "lastLoginAt": "2024-08-14T09:30:00Z",
    "createdAt": "2024-01-01T00:00:00Z"
  }
}
```

### 3.3 조직도 조회

전체 조직도 구조 조회

```http
GET /users/organization
```

**Query Parameters:**

- `includeUsers` (boolean): 사용자 정보 포함 여부 (기본값: false)
- `departmentId` (string): 특정 부서 하위 조직만 조회

**Response:**

```json
{
  "success": true,
  "data": {
    "root": {
      "id": "root",
      "name": "현대해상",
      "children": [
        {
          "id": "dept-it",
          "name": "IT본부",
          "parentId": "root",
          "children": [
            {
              "id": "dept-dev",
              "name": "개발팀",
              "parentId": "dept-it",
              "userCount": 25,
              "users": []
            }
          ]
        }
      ]
    }
  }
}
```

### 3.4 개인 그룹 관리

#### 3.4.1 개인 그룹 목록 조회

```http
GET /users/{userId}/groups
```

**Response:**

```json
{
  "success": true,
  "data": [
    {
      "id": "group-001",
      "name": "프로젝트팀",
      "description": "현재 프로젝트 멤버들",
      "memberCount": 5,
      "createdAt": "2024-08-01T00:00:00Z",
      "updatedAt": "2024-08-10T00:00:00Z"
    }
  ]
}
```

#### 3.4.2 개인 그룹 생성

```http
POST /users/{userId}/groups
```

**Request Body:**

```json
{
  "name": "새 프로젝트팀",
  "description": "신규 프로젝트 멤버들",
  "members": [
    {
      "userId": "user-001",
      "role": "leader"
    },
    {
      "userId": "user-002",
      "role": "member"
    }
  ]
}
```

## 4. 메일 API

### 4.1 메일함 목록 조회

사용자의 메일함 목록 조회

```http
GET /mail/mailboxes
```

**Response:**

```json
{
  "success": true,
  "data": [
    {
      "id": "inbox-001",
      "name": "받은편지함",
      "type": "inbox",
      "messageCount": 1250,
      "unreadCount": 23,
      "size": "2.5GB",
      "maxSize": "10GB"
    },
    {
      "id": "sent-001",
      "name": "보낸편지함",
      "type": "sent",
      "messageCount": 856,
      "unreadCount": 0,
      "size": "1.8GB",
      "maxSize": "10GB"
    }
  ]
}
```

### 4.2 메일 목록 조회

특정 메일함의 메일 목록 조회

```http
GET /mail/mailboxes/{mailboxId}/messages
```

**Query Parameters:**

- `page` (integer): 페이지 번호 (기본값: 0)
- `size` (integer): 페이지 크기 (기본값: 50)
- `sort` (string): 정렬 기준 (date, subject, sender)
- `order` (string): 정렬 순서 (asc, desc)
- `unreadOnly` (boolean): 읽지 않은 메일만 조회
- `hasAttachment` (boolean): 첨부파일이 있는 메일만 조회

**Example Request:**

```http
GET /mail/mailboxes/inbox-001/messages?page=0&size=20&sort=date&order=desc
```

**Response:**

```json
{
  "success": true,
  "data": {
    "content": [
      {
        "id": "msg-001",
        "messageId": "<msg-001@workith.com>",
        "threadId": "thread-001",
        "subject": "프로젝트 진행 현황 보고",
        "from": {
          "address": "kim@workith.com",
          "name": "김대리",
          "userId": "user-kim"
        },
        "to": [
          {
            "address": "hong@workith.com",
            "name": "홍길동",
            "userId": "user-hong"
          }
        ],
        "cc": [],
        "priority": 1,
        "flags": ["\\Seen"],
        "hasAttachment": true,
        "attachmentCount": 2,
        "size": 1048576,
        "receivedDate": "2024-08-14T10:30:00Z",
        "sentDate": "2024-08-14T10:25:00Z"
      }
    ],
    "totalElements": 1250,
    "totalPages": 63,
    "size": 20,
    "number": 0
  }
}
```

### 4.3 메일 상세 조회

특정 메일의 상세 내용 조회

```http
GET /mail/messages/{messageId}
```

**Response:**

```json
{
  "success": true,
  "data": {
    "id": "msg-001",
    "messageId": "<msg-001@workith.com>",
    "threadId": "thread-001",
    "subject": "프로젝트 진행 현황 보고",
    "from": {
      "address": "kim@workith.com",
      "name": "김대리",
      "userId": "user-kim"
    },
    "to": [
      {
        "address": "hong@workith.com",
        "name": "홍길동",
        "userId": "user-hong"
      }
    ],
    "cc": [],
    "bcc": [],
    "replyTo": "kim@workith.com",
    "priority": 1,
    "flags": ["\\Seen"],
    "bodyText": "안녕하세요. 프로젝트 진행 현황을 보고드립니다...",
    "bodyHtml": "<html><body>안녕하세요. 프로젝트 진행 현황을 보고드립니다...</body></html>",
    "attachments": [
      {
        "id": "att-001",
        "filename": "진행현황.xlsx",
        "contentType": "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "size": 524288,
        "downloadUrl": "/mail/attachments/att-001/download"
      }
    ],
    "receivedDate": "2024-08-14T10:30:00Z",
    "sentDate": "2024-08-14T10:25:00Z",
    "readAt": "2024-08-14T10:35:00Z"
  }
}
```

### 4.4 메일 전송

새 메일 전송

```http
POST /mail/messages
```

**Request Body:**

```json
{
  "to": [
    {
      "address": "kim@workith.com",
      "name": "김대리"
    }
  ],
  "cc": [],
  "bcc": [],
  "subject": "회의 일정 안내",
  "bodyText": "안녕하세요. 내일 오후 2시에 회의실에서 만나요.",
  "bodyHtml": "<p>안녕하세요. <b>내일 오후 2시</b>에 회의실에서 만나요.</p>",
  "priority": 1,
  "options": {
    "requestDeliveryReceipt": false,
    "requestReadReceipt": true,
    "importance": "normal",
    "scheduledSendTime": null
  },
  "attachments": [
    {
      "filename": "회의안건.pdf",
      "contentType": "application/pdf",
      "data": "base64_encoded_file_data"
    }
  ]
}
```

**Response:**

```json
{
  "success": true,
  "data": {
    "messageId": "msg-new-001",
    "status": "sent",
    "sentAt": "2024-08-14T11:00:00Z",
    "recipients": [
      {
        "address": "kim@workith.com",
        "status": "delivered"
      }
    ]
  }
}
```

### 4.5 메일 상태 변경

메일 읽음/안읽음 상태 변경

```http
PUT /mail/messages/{messageId}/status
```

**Request Body:**

```json
{
  "flags": ["\\Seen", "\\Flagged"],
  "action": "add"
}
```

**Response:**

```json
{
  "success": true,
  "data": {
    "messageId": "msg-001",
    "flags": ["\\Seen", "\\Flagged"],
    "updatedAt": "2024-08-14T11:05:00Z"
  }
}
```

### 4.6 메일 삭제

메일을 휴지통으로 이동

```http
DELETE /mail/messages/{messageId}
```

**Response:**

```json
{
  "success": true,
  "message": "메일이 휴지통으로 이동되었습니다"
}
```

### 4.7 메일 검색

통합 메일 검색

```http
POST /mail/search
```

**Request Body:**

```json
{
  "query": "프로젝트 AND 현황",
  "filters": {
    "dateRange": {
      "from": "2024-08-01T00:00:00Z",
      "to": "2024-08-14T23:59:59Z"
    },
    "from": "kim@workith.com",
    "to": "hong@workith.com",
    "hasAttachments": true,
    "priority": [1, 2],
    "tags": ["urgent", "project"]
  },
  "sort": {
    "field": "sentDate",
    "order": "desc"
  },
  "pagination": {
    "page": 0,
    "size": 20
  }
}
```

**Response:**

```json
{
  "success": true,
  "data": {
    "hits": [
      {
        "id": "msg-001",
        "score": 0.95,
        "highlight": {
          "subject": ["<em>프로젝트</em> 진행 <em>현황</em> 보고"],
          "body": ["<em>프로젝트</em>의 진행 <em>현황</em>을 보고드립니다"]
        },
        "message": {
          "id": "msg-001",
          "subject": "프로젝트 진행 현황 보고",
          "from": {
            "address": "kim@workith.com",
            "name": "김대리"
          },
          "sentDate": "2024-08-14T10:25:00Z"
        }
      }
    ],
    "total": 1,
    "maxScore": 0.95,
    "queryTime": 45
  }
}
```

## 5. 파일 관리 API

### 5.1 파일 업로드

#### 5.1.1 단순 업로드

Phase 1 MVP: 최대 10MB 파일을 위한 단순 업로드

```http
POST /api/v1/attachments/upload
```

**Request:**

- Content-Type: multipart/form-data
- Headers: Authorization: Bearer {jwt_token}

```
Content-Disposition: form-data; name="file"; filename="document.pdf"
Content-Type: application/pdf

[Binary file data]

Content-Disposition: form-data; name="messageId"
a1b2c3d4-e5f6-7890-abcd-ef1234567890

Content-Disposition: form-data; name="drmPolicy"
confidential
```

**Response:**

```json
{
  "success": true,
  "data": {
    "attachmentId": "att-001",
    "fileName": "document.pdf",
    "originalName": "중요문서.pdf", 
    "contentType": "application/pdf",
    "size": 1048576,
    "fileHash": "sha256:abc123def456...",
    "uploadedAt": "2024-08-14T11:00:00Z",
    "minioObjectKey": "attachments/2024/08/14/att-001.pdf",
    "thumbnailUrl": "/api/v1/attachments/att-001/thumbnail",
    "downloadUrl": "/api/v1/attachments/att-001/download"
  }
}
```

#### 5.1.2 멀티파트 업로드 (Phase 2)

**참고**: Phase 1 MVP에서는 미지원. Phase 2에서 대용량 파일 지원 예정

**Step 1: 멀티파트 업로드 초기화**

```http
POST /api/v1/attachments/multipart/init
```

**Request:**

```json
{
  "fileName": "large-file.zip",
  "fileSize": 104857600,
  "contentType": "application/zip",
  "messageId": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
  "chunkSize": 5242880
}
```

**Response:**

```json
{
  "success": true,
  "data": {
    "uploadId": "upload-001",
    "partCount": 20,
    "presignedUrls": [
      "https://minio.workith.com/mail-attachments/temp/upload-001?uploadId=upload-001&partNumber=1",
      "https://minio.workith.com/mail-attachments/temp/upload-001?uploadId=upload-001&partNumber=2",
      "..."
    ],
    "expiresAt": "2024-08-14T12:00:00Z"
  }
}
```

**Step 2: 파트별 업로드 (클라이언트가 직접 MinIO로 업로드)**

```http
PUT https://minio.workith.com/mail-attachments/temp/upload-001?uploadId=upload-001&partNumber=1
Content-Type: application/octet-stream
Content-Length: 5242880

[Binary chunk data]
```

**Step 3: 멀티파트 업로드 완료**

```http
POST /api/v1/attachments/multipart/{uploadId}/complete
```

**Request:**

```json
{
  "parts": [
    {
      "partNumber": 1,
      "etag": "\"9bb58f26192e4ba00f01e2e7b136bbd8\""
    },
    {
      "partNumber": 2,
      "etag": "\"2b36797d192e4ba00f01e2e7b136bbd8\""
    }
  ]
}
```

**Response:**

```json
{
  "success": true,
  "data": {
    "attachmentId": "att-002",
    "fileName": "large-file.zip",
    "originalName": "대용량파일.zip",
    "contentType": "application/zip",
    "size": 104857600,
    "fileHash": "sha256:def789ghi012...",
    "minioObjectKey": "attachments/2024/08/14/att-002.zip",
    "uploadedAt": "2024-08-14T11:30:00Z"
  }
}
```

### 5.2 파일 다운로드

#### 5.2.1 Pre-signed URL 생성

보안이 강화된 다운로드 URL 생성

```http
GET /api/v1/attachments/{attachmentId}/download-url
```

**Query Parameters:**

- `inline` (boolean): 인라인 표시 여부 (기본값: false)
- `expires` (number): 만료 시간(분) (기본값: 60, 최대: 1440)

**Response:**

```json
{
  "success": true,
  "data": {
    "downloadUrl": "https://minio.workith.com/mail-attachments/signed-url...",
    "expiresAt": "2024-08-14T12:00:00Z",
    "maxDownloads": 5,
    "attachmentInfo": {
      "fileName": "document.pdf",
      "originalName": "중요문서.pdf",
      "contentType": "application/pdf",
      "size": 1048576
    }
  }
}
```

#### 5.2.2 직접 다운로드

서버를 통한 직접 다운로드

```http
GET /api/v1/attachments/{attachmentId}/download
```

**Headers:**

- `Range` (optional): bytes=start-end (부분 다운로드)

**Response:**

- Content-Type: 파일의 실제 MIME Type
- Content-Disposition: attachment; filename="원본파일명.확장자"
- Content-Length: 파일 크기
- Accept-Ranges: bytes
- ETag: 파일 해시
- Last-Modified: 최종 수정일시
- Binary file data

### 5.3 썸네일 및 미리보기

#### 5.3.1 썸네일 이미지 조회

```http
GET /api/v1/attachments/{attachmentId}/thumbnail
```

**Query Parameters:**

- `size` (enum): 썸네일 크기 - small(150x150), medium(300x300), large(800x600)

**Response:**

- Content-Type: image/jpeg
- Cache-Control: public, max-age=3600
- Binary image data

#### 5.3.2 미리보기 정보 조회

```http
GET /api/v1/attachments/{attachmentId}/preview-info
```

**Response:**

```json
{
  "success": true,
  "data": {
    "attachmentId": "att-001",
    "previewAvailable": true,
    "previewType": "image",
    "thumbnailGenerated": true,
    "thumbnailUrls": {
      "small": "/api/v1/attachments/att-001/thumbnail?size=small",
      "medium": "/api/v1/attachments/att-001/thumbnail?size=medium",
      "large": "/api/v1/attachments/att-001/thumbnail?size=large"
    },
    "metadata": {
      "pages": 5,
      "author": "홍길동",
      "title": "중요 보고서",
      "createdDate": "2024-08-14T00:00:00Z",
      "modifiedDate": "2024-08-14T10:00:00Z",
      "application": "Microsoft Word"
    }
  }
}
```

### 5.4 파일 삭제

#### 5.4.1 첨부파일 삭제

```http
DELETE /api/v1/attachments/{attachmentId}
```

**Response:**

```json
{
  "success": true,
  "data": {
    "attachmentId": "att-001",
    "deletedAt": "2024-08-14T12:00:00Z",
    "message": "파일이 성공적으로 삭제되었습니다."
  }
}
```

### 5.5 업로드 진행률 WebSocket

#### 5.5.1 WebSocket 연결

```
WSS /ws/upload-progress?token={jwt_token}
```

#### 5.5.2 메시지 프로토콜

**구독 요청:**

```json
{
  "type": "SUBSCRIBE",
  "uploadId": "upload-001"
}
```

**진행률 업데이트:**

```json
{
  "type": "UPLOAD_PROGRESS",
  "data": {
    "uploadId": "upload-001",
    "fileName": "large-file.zip",
    "totalSize": 104857600,
    "uploadedSize": 52428800,
    "progress": 50.0,
    "speed": 1048576,
    "remainingTime": 50,
    "currentPart": 10,
    "totalParts": 20
  }
}
```

**상태 변경:**

```json
{
  "type": "UPLOAD_STATUS",
  "data": {
    "uploadId": "upload-001",
    "status": "COMPLETED",
    "attachmentId": "att-002"
  }
}
```

### 5.6 파일 공유 링크 생성

내부 사용자간 파일 공유를 위한 링크 생성

```http
POST /api/v1/attachments/{attachmentId}/share
```

**Request Body:**

```json
{
  "permissions": ["read"],
  "expiryDate": "2024-08-21T23:59:59Z",
  "password": "optional_password",
  "allowDownload": true
}
```

**Response:**

```json
{
  "success": true,
  "data": {
    "shareId": "share-001",
    "shareLink": "https://share.workith.com/s/share-001",
    "accessToken": "token_for_access",
    "expiryDate": "2024-08-21T23:59:59Z",
    "createdAt": "2024-08-14T11:15:00Z"
  }
}
```

## 6. 관리자 API

### 6.1 시스템 통계 조회

시스템 전반적인 통계 정보

```http
GET /admin/statistics
```

**Query Parameters:**

- `period` (string): 기간 (day, week, month, year)
- `from` (string): 시작 날짜 (ISO 8601)
- `to` (string): 종료 날짜 (ISO 8601)

**Response:**

```json
{
  "success": true,
  "data": {
    "users": {
      "total": 10000,
      "active": 9856,
      "inactive": 144,
      "newUsers": 23
    },
    "mail": {
      "totalMessages": 5842354,
      "sentToday": 12543,
      "receivedToday": 18765,
      "averageSize": "2.3MB"
    },
    "storage": {
      "totalUsed": "45.7TB",
      "totalCapacity": "100TB",
      "usageRate": 0.457,
      "userAverage": "4.7GB"
    },
    "performance": {
      "averageResponseTime": "1.2s",
      "uptime": "99.95%",
      "activeConnections": 2345
    }
  }
}
```

### 6.2 사용자 관리

#### 6.2.1 사용자 상태 변경

```http
PUT /admin/users/{userId}/status
```

**Request Body:**

```json
{
  "status": "inactive",
  "reason": "퇴사",
  "effectiveDate": "2024-08-15T00:00:00Z"
}
```

#### 6.2.2 사용자 권한 변경

```http
PUT /admin/users/{userId}/permissions
```

**Request Body:**

```json
{
  "permissions": ["MAIL_SEND", "MAIL_RECEIVE", "FILE_UPLOAD", "ADMIN_VIEW"],
  "roles": ["user", "department_admin"]
}
```

### 6.3 시스템 설정

#### 6.3.1 메일 정책 설정 조회

```http
GET /admin/settings/mail-policy
```

**Response:**

```json
{
  "success": true,
  "data": {
    "maxMessageSize": 104857600,
    "maxAttachmentSize": 52428800,
    "allowedFileTypes": [".pdf", ".doc", ".docx", ".xlsx", ".jpg", ".png"],
    "blockedFileTypes": [".exe", ".bat", ".scr"],
    "retentionPolicy": {
      "inbox": "3years",
      "sent": "3years",
      "trash": "30days"
    },
    "securityPolicy": {
      "virusScanEnabled": true,
      "dlpEnabled": true,
      "externalMailWarning": true
    }
  }
}
```

#### 6.3.2 메일 정책 설정 업데이트

```http
PUT /admin/settings/mail-policy
```

**Request Body:**

```json
{
  "maxMessageSize": 104857600,
  "maxAttachmentSize": 52428800,
  "allowedFileTypes": [".pdf", ".doc", ".docx", ".xlsx", ".jpg", ".png"],
  "retentionPolicy": {
    "inbox": "5years",
    "sent": "5years",
    "trash": "30days"
  }
}
```

## 7. 웹훅 API

### 7.1 웹훅 등록

이벤트 알림을 위한 웹훅 등록

```http
POST /webhooks
```

**Request Body:**

```json
{
  "url": "https://your-app.com/webhook/mail-events",
  "events": ["mail.received", "mail.sent", "user.login"],
  "secret": "webhook_secret_key",
  "active": true
}
```

**Response:**

```json
{
  "success": true,
  "data": {
    "webhookId": "webhook-001",
    "url": "https://your-app.com/webhook/mail-events",
    "events": ["mail.received", "mail.sent", "user.login"],
    "secret": "webhook_secret_key",
    "active": true,
    "createdAt": "2024-08-14T11:30:00Z"
  }
}
```

### 7.2 웹훅 이벤트 예시

```json
{
  "event": "mail.received",
  "timestamp": "2024-08-14T11:35:00Z",
  "data": {
    "messageId": "msg-new-002",
    "userId": "user-hong",
    "from": "kim@workith.com",
    "subject": "회의 일정 변경",
    "receivedAt": "2024-08-14T11:35:00Z"
  }
}
```

## 8. 페이징 및 정렬

### 8.1 페이징 파라미터

- `page`: 페이지 번호 (0부터 시작)
- `size`: 페이지 크기 (최대 100)
- `sort`: 정렬 필드
- `order`: 정렬 순서 (asc, desc)

### 8.2 페이징 응답 구조

```json
{
  "content": [],
  "totalElements": 1000,
  "totalPages": 50,
  "size": 20,
  "number": 0,
  "first": true,
  "last": false,
  "numberOfElements": 20
}
```

## 9. 에러 코드

### 9.1 인증 관련 에러

| 코드     | 메시지                   | 설명                         |
| -------- | ------------------------ | ---------------------------- |
| AUTH_001 | 유효하지 않은 토큰입니다 | JWT 토큰이 유효하지 않음     |
| AUTH_002 | 토큰이 만료되었습니다    | JWT 토큰이 만료됨            |
| AUTH_003 | 권한이 부족합니다        | 해당 리소스에 접근 권한 없음 |
| AUTH_004 | 로그인이 필요합니다      | 인증되지 않은 요청           |

### 9.2 요청 관련 에러

| 코드    | 메시지                          | 설명                         |
| ------- | ------------------------------- | ---------------------------- |
| REQ_001 | 필수 파라미터가 누락되었습니다  | 필수 파라미터 누락           |
| REQ_002 | 잘못된 파라미터 값입니다        | 파라미터 값이 유효하지 않음  |
| REQ_003 | 요청 본문이 올바르지 않습니다   | JSON 형식 오류               |
| REQ_004 | 파일 크기가 제한을 초과했습니다 | 업로드 파일이 크기 제한 초과 |

### 9.3 비즈니스 로직 에러

| 코드    | 메시지                    | 설명                          |
| ------- | ------------------------- | ----------------------------- |
| BIZ_001 | 메일함을 찾을 수 없습니다 | 요청한 메일함이 존재하지 않음 |
| BIZ_002 | 메일을 찾을 수 없습니다   | 요청한 메일이 존재하지 않음   |
| BIZ_003 | 파일을 찾을 수 없습니다   | 요청한 파일이 존재하지 않음   |
| BIZ_004 | 메일함 용량이 부족합니다  | 메일함 용량 초과              |

## 10. API 사용 제한

### 10.1 Rate Limiting

- **일반 사용자**: 분당 1,000 requests
- **관리자**: 분당 5,000 requests
- **시스템 계정**: 분당 10,000 requests

### 10.2 Rate Limit 응답 헤더

```http
X-RateLimit-Limit: 1000
X-RateLimit-Remaining: 999
X-RateLimit-Reset: 1692014400
```

### 10.3 Rate Limit 초과 시 응답

```json
{
  "success": false,
  "error": {
    "code": "RATE_LIMIT_EXCEEDED",
    "message": "요청 제한을 초과했습니다. 잠시 후 다시 시도해주세요.",
    "retryAfter": 60
  }
}
```

## 11. SDK 및 코드 예시

### 11.1 JavaScript/Node.js 예시

```javascript
// JWT 토큰을 사용한 API 호출
const axios = require("axios")

const apiClient = axios.create({
  baseURL: "https://api.workith-mail.com/v1",
  headers: {
    Authorization: `Bearer ${accessToken}`,
    "Content-Type": "application/json",
  },
})

// 메일 목록 조회
async function getMailList(mailboxId, page = 0, size = 20) {
  try {
    const response = await apiClient.get(
      `/mail/mailboxes/${mailboxId}/messages`,
      {
        params: { page, size, sort: "date", order: "desc" },
      }
    )
    return response.data
  } catch (error) {
    console.error("API 호출 실패:", error.response.data)
    throw error
  }
}

// 메일 전송
async function sendMail(mailData) {
  try {
    const response = await apiClient.post("/mail/messages", mailData)
    return response.data
  } catch (error) {
    console.error("메일 전송 실패:", error.response.data)
    throw error
  }
}
```

### 11.2 Python 예시

```python
import requests
import json

class WorkithMailAPI:
    def __init__(self, base_url, access_token):
        self.base_url = base_url
        self.headers = {
            'Authorization': f'Bearer {access_token}',
            'Content-Type': 'application/json'
        }

    def get_mail_list(self, mailbox_id, page=0, size=20):
        url = f"{self.base_url}/mail/mailboxes/{mailbox_id}/messages"
        params = {
            'page': page,
            'size': size,
            'sort': 'date',
            'order': 'desc'
        }

        response = requests.get(url, headers=self.headers, params=params)
        response.raise_for_status()
        return response.json()

    def send_mail(self, mail_data):
        url = f"{self.base_url}/mail/messages"

        response = requests.post(url, headers=self.headers, json=mail_data)
        response.raise_for_status()
        return response.json()

# 사용 예시
api = WorkithMailAPI('https://api.workith-mail.com/v1', 'your_access_token')
mail_list = api.get_mail_list('inbox-001', page=0, size=10)
```

## 12. 버전 관리

### 12.1 API 버전

현재 API 버전: v1
지원 버전: v1

### 12.2 버전 지정 방법

- URL 경로: `/v1/mail/messages`
- 헤더: `Accept: application/vnd.workith.v1+json`

### 12.3 Deprecated API

향후 제거 예정인 API는 응답 헤더에 표시됩니다:

```http
Warning: 299 "Deprecated API. Use /v2/mail/messages instead"
```

---

**문서 작성자**: [API 개발팀]
**문서 검토자**: [시니어 개발자], [아키텍트]
**최종 승인자**: [개발팀 리드]
**다음 업데이트**: 2024-09-14
**관련 문서**: API 설계서, 인증 가이드, SDK 문서
