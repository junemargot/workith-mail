# 사내 메일 시스템 API 설계서

## 1. 개요

### 1.1 문서 목적

본 문서는 사내 메일 시스템의 RESTful API 설계를 정의하고, 각 엔드포인트의 요청/응답 형식을 명시합니다.

### 1.2 API 설계 원칙

- **RESTful**: REST 아키텍처 스타일 준수
- **일관성**: 일관된 API 응답 형식
- **확장성**: 버전 관리를 통한 하위 호환성
- **보안성**: 인증/인가 및 입력 검증
- **문서화**: OpenAPI 3.0 스펙 준수

### 1.3 API 버전 관리

- **URL 버전 관리**: `/api/v1/`, `/api/v2/`
- **헤더 버전 관리**: `API-Version: v1`
- **현재 버전**: v1.0

## 2. API 개요

### 2.1 Base URL

```
개발환경: https://dev-mail-api.company.com/api/v1
테스트환경: https://test-mail-api.company.com/api/v1
운영환경: https://mail-api.company.com/api/v1
```

### 2.2 인증 방식

- **JWT Token**: Bearer 토큰 방식
- **API Key**: 외부 시스템 연동용
- **OAuth 2.0**: 써드파티 앱 연동용

### 2.3 공통 응답 형식

```json
{
  "success": true,
  "data": {},
  "message": "요청이 성공적으로 처리되었습니다.",
  "timestamp": "2025-08-14T10:30:00Z",
  "requestId": "req_1234567890"
}
```

### 2.4 오류 응답 형식

```json
{
  "success": false,
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "입력 데이터가 올바르지 않습니다.",
    "details": [
      {
        "field": "email",
        "message": "유효한 이메일 주소를 입력해주세요."
      }
    ]
  },
  "timestamp": "2025-08-14T10:30:00Z",
  "requestId": "req_1234567890"
}
```

## 3. API 엔드포인트

### 3.1 인증 API

#### 3.1.1 로그인

```http
POST /api/v1/auth/login
```

**Request Body:**

```json
{
  "username": "john.doe",
  "password": "password123",
  "rememberMe": false,
  "deviceInfo": {
    "deviceId": "device_123",
    "deviceName": "John's Laptop",
    "userAgent": "Mozilla/5.0..."
  }
}
```

**Response:**

```json
{
  "success": true,
  "data": {
    "accessToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
    "refreshToken": "refresh_token_here",
    "expiresIn": 3600,
    "user": {
      "userId": 1234,
      "username": "john.doe",
      "email": "john.doe@company.com",
      "fullName": "홍길동",
      "department": "개발팀",
      "permissions": ["MAIL_READ", "MAIL_WRITE"]
    }
  }
}
```

#### 3.1.2 SSO 로그인

```http
POST /api/v1/auth/sso/saml
```

**Request Body:**

```json
{
  "samlResponse": "base64_encoded_saml_response",
  "relayState": "optional_relay_state"
}
```

#### 3.1.3 토큰 갱신

```http
POST /api/v1/auth/refresh
```

**Request Body:**

```json
{
  "refreshToken": "refresh_token_here"
}
```

#### 3.1.4 로그아웃

```http
POST /api/v1/auth/logout
```

**Request Headers:**

```
Authorization: Bearer {accessToken}
```

### 3.2 사용자 관리 API

#### 3.2.1 사용자 목록 조회

```http
GET /api/v1/users?page=1&size=20&search=홍길동&department=개발팀
```

**Query Parameters:**

- `page`: 페이지 번호 (기본값: 1)
- `size`: 페이지 크기 (기본값: 20, 최대: 100)
- `search`: 검색어 (이름, 이메일, 사번)
- `department`: 부서명
- `status`: 사용자 상태 (ACTIVE, INACTIVE)

**Response:**

```json
{
  "success": true,
  "data": {
    "users": [
      {
        "userId": 1234,
        "employeeId": "EMP001234",
        "username": "john.doe",
        "email": "john.doe@company.com",
        "fullName": "홍길동",
        "department": {
          "orgId": 1,
          "orgName": "개발팀"
        },
        "position": "선임개발자",
        "status": "ACTIVE",
        "lastLoginAt": "2025-08-14T09:30:00Z"
      }
    ],
    "pagination": {
      "page": 1,
      "size": 20,
      "total": 150,
      "totalPages": 8
    }
  }
}
```

#### 3.2.2 사용자 상세 조회

```http
GET /api/v1/users/{userId}
```

#### 3.2.3 사용자 생성

```http
POST /api/v1/users
```

**Request Body:**

```json
{
  "employeeId": "EMP001234",
  "username": "john.doe",
  "email": "john.doe@company.com",
  "password": "temporaryPassword123!",
  "fullName": "홍길동",
  "firstName": "길동",
  "lastName": "홍",
  "departmentId": 1,
  "position": "선임개발자",
  "phone": "02-1234-5678",
  "mobile": "010-1234-5678",
  "quotaLimit": 5368709120
}
```

#### 3.2.4 사용자 정보 수정

```http
PUT /api/v1/users/{userId}
```

#### 3.2.5 사용자 비활성화

```http
DELETE /api/v1/users/{userId}
```

### 3.3 조직 관리 API

#### 3.3.1 조직도 조회

```http
GET /api/v1/organizations?includeUsers=true
```

**Response:**

```json
{
  "success": true,
  "data": {
    "organizations": [
      {
        "orgId": 1,
        "parentId": null,
        "orgCode": "COMPANY",
        "orgName": "주식회사 워키스",
        "orgType": "COMPANY",
        "level": 1,
        "children": [
          {
            "orgId": 2,
            "parentId": 1,
            "orgCode": "DEV",
            "orgName": "개발본부",
            "orgType": "DIVISION",
            "level": 2,
            "manager": {
              "userId": 1001,
              "fullName": "김개발",
              "email": "kim.dev@company.com"
            },
            "userCount": 25,
            "children": []
          }
        ]
      }
    ]
  }
}
```

#### 3.3.2 부서별 사용자 조회

```http
GET /api/v1/organizations/{orgId}/users
```

### 3.4 그룹 관리 API

#### 3.4.1 그룹 목록 조회

```http
GET /api/v1/groups?type=USER_DEFINED&owner=me
```

**Response:**

```json
{
  "success": true,
  "data": {
    "groups": [
      {
        "groupId": 1,
        "groupName": "프로젝트 A팀",
        "groupType": "USER_DEFINED",
        "description": "프로젝트 A 관련 멤버",
        "owner": {
          "userId": 1234,
          "fullName": "홍길동"
        },
        "memberCount": 5,
        "isPublic": true,
        "createdAt": "2025-08-14T09:00:00Z"
      }
    ]
  }
}
```

#### 3.4.2 그룹 생성

```http
POST /api/v1/groups
```

**Request Body:**

```json
{
  "groupName": "프로젝트 B팀",
  "description": "프로젝트 B 관련 멤버",
  "isPublic": true,
  "maxMembers": 50,
  "members": [1235, 1236, 1237]
}
```

#### 3.4.3 그룹 멤버 추가

```http
POST /api/v1/groups/{groupId}/members
```

**Request Body:**

```json
{
  "userIds": [1238, 1239],
  "role": "MEMBER"
}
```

### 3.5 메일박스 API

#### 3.5.1 메일박스 목록 조회

```http
GET /api/v1/mailboxes
```

**Response:**

```json
{
  "success": true,
  "data": {
    "mailboxes": [
      {
        "mailboxId": 1,
        "mailboxName": "받은편지함",
        "mailboxType": "INBOX",
        "path": "INBOX",
        "messageCount": 150,
        "unseenCount": 5,
        "subscribed": true,
        "children": []
      },
      {
        "mailboxId": 2,
        "mailboxName": "보낸편지함",
        "mailboxType": "SENT",
        "path": "Sent",
        "messageCount": 89,
        "unseenCount": 0,
        "subscribed": true,
        "children": []
      }
    ]
  }
}
```

#### 3.5.2 메일박스 생성

```http
POST /api/v1/mailboxes
```

**Request Body:**

```json
{
  "mailboxName": "중요 메일",
  "parentId": 1,
  "subscribed": true
}
```

### 3.6 메일 메시지 API

#### 3.6.1 메시지 목록 조회

```http
GET /api/v1/mailboxes/{mailboxId}/messages?page=1&size=50&sort=date&order=desc
```

**Query Parameters:**

- `page`: 페이지 번호
- `size`: 페이지 크기
- `sort`: 정렬 기준 (date, subject, sender, size)
- `order`: 정렬 방향 (asc, desc)
- `search`: 검색어
- `from`: 발신자 필터
- `hasAttachments`: 첨부파일 여부
- `unread`: 읽지 않은 메시지만

**Response:**

```json
{
  "success": true,
  "data": {
    "messages": [
      {
        "messageId": 12345,
        "uid": 1001,
        "subject": "프로젝트 진행 상황 보고",
        "sender": {
          "email": "sender@company.com",
          "name": "김발신"
        },
        "recipients": [
          {
            "type": "TO",
            "email": "john.doe@company.com",
            "name": "홍길동"
          }
        ],
        "dateSent": "2025-08-14T09:30:00Z",
        "dateReceived": "2025-08-14T09:30:05Z",
        "flags": ["\\Seen"],
        "hasAttachments": true,
        "size": 15360,
        "priority": "normal",
        "labels": [
          {
            "labelId": 1,
            "labelName": "중요",
            "color": "#ff0000"
          }
        ]
      }
    ],
    "pagination": {
      "page": 1,
      "size": 50,
      "total": 150,
      "totalPages": 3
    }
  }
}
```

#### 3.6.2 메시지 상세 조회

```http
GET /api/v1/messages/{messageId}
```

**Response:**

```json
{
  "success": true,
  "data": {
    "messageId": 12345,
    "subject": "프로젝트 진행 상황 보고",
    "sender": {
      "email": "sender@company.com",
      "name": "김발신"
    },
    "recipients": [
      {
        "type": "TO",
        "email": "john.doe@company.com",
        "name": "홍길동"
      }
    ],
    "bodyText": "안녕하세요. 프로젝트 진행 상황을 보고드립니다.",
    "bodyHtml": "<p>안녕하세요. 프로젝트 진행 상황을 보고드립니다.</p>",
    "headers": {
      "Message-ID": "<msg123@company.com>",
      "In-Reply-To": "<prev-msg@company.com>",
      "References": "<thread-msg@company.com>"
    },
    "attachments": [
      {
        "attachmentId": 101,
        "filename": "project_report.pdf",
        "contentType": "application/pdf",
        "size": 102400,
        "isInline": false
      }
    ],
    "dateSent": "2025-08-14T09:30:00Z",
    "flags": ["\\Seen"],
    "drmProtected": false,
    "encryptionInfo": null
  }
}
```

#### 3.6.3 메시지 작성 및 발송

```http
POST /api/v1/messages
```

**Request Body:**

```json
{
  "to": [
    {
      "email": "recipient@company.com",
      "name": "수신자"
    }
  ],
  "cc": [],
  "bcc": [],
  "subject": "회의 일정 안내",
  "bodyText": "다음 주 화요일 오후 2시에 회의가 있습니다.",
  "bodyHtml": "<p>다음 주 화요일 오후 2시에 회의가 있습니다.</p>",
  "priority": "normal",
  "requestReadReceipt": false,
  "attachments": [
    {
      "filename": "agenda.pdf",
      "content": "base64_encoded_content",
      "contentType": "application/pdf"
    }
  ],
  "scheduledSendAt": null,
  "drmProtected": false,
  "saveToSent": true
}
```

**Response:**

```json
{
  "success": true,
  "data": {
    "messageId": 12346,
    "status": "SENT",
    "sentAt": "2025-08-14T10:45:00Z",
    "deliveryInfo": [
      {
        "recipient": "recipient@company.com",
        "status": "DELIVERED",
        "deliveredAt": "2025-08-14T10:45:02Z"
      }
    ]
  }
}
```

#### 3.6.4 임시저장

```http
POST /api/v1/messages/draft
```

#### 3.6.5 예약발송

```http
POST /api/v1/messages/schedule
```

**Request Body:**

```json
{
  "messageData": {
    // 메시지 데이터 (위와 동일)
  },
  "scheduledSendAt": "2025-08-15T09:00:00Z"
}
```

#### 3.6.6 메일 회수

```http
POST /api/v1/messages/{messageId}/recall
```

**Request Body:**

```json
{
  "reason": "잘못된 내용이 포함되어 있습니다.",
  "notifyRecipients": true
}
```

#### 3.6.7 메시지 플래그 업데이트

```http
PUT /api/v1/messages/{messageId}/flags
```

**Request Body:**

```json
{
  "flags": ["\\Seen", "\\Flagged"],
  "action": "SET" // SET, ADD, REMOVE
}
```

### 3.7 첨부파일 API

#### 3.7.1 첨부파일 다운로드

```http
GET /api/v1/attachments/{attachmentId}/download
```

**Response Headers:**

```
Content-Type: application/pdf
Content-Disposition: attachment; filename="document.pdf"
Content-Length: 102400
```

#### 3.7.2 첨부파일 업로드

```http
POST /api/v1/attachments/upload
```

**Request (multipart/form-data):**

```
Content-Type: multipart/form-data

file: (binary data)
filename: document.pdf
```

**Response:**

```json
{
  "success": true,
  "data": {
    "attachmentId": "temp_attachment_123",
    "filename": "document.pdf",
    "size": 102400,
    "contentType": "application/pdf",
    "uploadedAt": "2025-08-14T10:00:00Z",
    "expiresAt": "2025-08-14T12:00:00Z"
  }
}
```

### 3.8 검색 API

#### 3.8.1 전문 검색

```http
GET /api/v1/search/messages?q=프로젝트&from=2025-08-01&to=2025-08-14&mailbox=all
```

**Query Parameters:**

- `q`: 검색어
- `from`: 시작 날짜
- `to`: 종료 날짜
- `mailbox`: 검색 대상 메일박스
- `sender`: 발신자 필터
- `hasAttachments`: 첨부파일 여부
- `size`: 메시지 크기 필터

**Response:**

```json
{
  "success": true,
  "data": {
    "messages": [
      // 메시지 목록 (위와 동일한 형식)
    ],
    "searchInfo": {
      "query": "프로젝트",
      "totalResults": 25,
      "searchTime": 120,
      "suggestions": ["프로젝트 A", "프로젝트 관리"]
    }
  }
}
```

#### 3.8.2 사용자 검색

```http
GET /api/v1/search/users?q=홍길동
```

### 3.9 라벨 관리 API

#### 3.9.1 라벨 목록 조회

```http
GET /api/v1/labels
```

**Response:**

```json
{
  "success": true,
  "data": {
    "labels": [
      {
        "labelId": 1,
        "labelName": "중요",
        "color": "#ff0000",
        "messageCount": 15,
        "isSystem": false,
        "sortOrder": 1
      }
    ]
  }
}
```

#### 3.9.2 라벨 생성

```http
POST /api/v1/labels
```

**Request Body:**

```json
{
  "labelName": "프로젝트 A",
  "color": "#00ff00",
  "sortOrder": 1
}
```

#### 3.9.3 메시지에 라벨 적용

```http
POST /api/v1/messages/{messageId}/labels
```

**Request Body:**

```json
{
  "labelIds": [1, 2, 3]
}
```

### 3.10 필터 관리 API

#### 3.10.1 필터 목록 조회

```http
GET /api/v1/filters
```

#### 3.10.2 필터 생성

```http
POST /api/v1/filters
```

**Request Body:**

```json
{
  "filterName": "스팸 필터",
  "conditions": [
    {
      "field": "sender",
      "operator": "contains",
      "value": "spam"
    },
    {
      "field": "subject",
      "operator": "contains",
      "value": "[광고]"
    }
  ],
  "actions": [
    {
      "action": "moveToFolder",
      "parameters": {
        "folderId": 5
      }
    },
    {
      "action": "addLabel",
      "parameters": {
        "labelId": 2
      }
    }
  ],
  "matchType": "any",
  "priority": 1,
  "enabled": true
}
```

### 3.11 통계 및 분석 API

#### 3.11.1 사용자 메일 통계

```http
GET /api/v1/analytics/user/{userId}/stats?period=7d
```

**Response:**

```json
{
  "success": true,
  "data": {
    "period": "7d",
    "statistics": {
      "messagesReceived": 145,
      "messagesSent": 67,
      "storageUsed": 5234567890,
      "storageQuota": 5368709120,
      "topSenders": [
        {
          "email": "colleague@company.com",
          "count": 23
        }
      ],
      "dailyActivity": [
        {
          "date": "2025-08-14",
          "received": 21,
          "sent": 8
        }
      ]
    }
  }
}
```

#### 3.11.2 시스템 전체 통계

```http
GET /api/v1/analytics/system/stats?period=30d
```

### 3.12 알림 API

#### 3.12.1 실시간 알림 (WebSocket)

```javascript
// WebSocket 연결
const ws = new WebSocket('wss://mail-api.company.com/api/v1/notifications/ws');

// 메시지 수신
ws.onmessage = function(event) {
  const notification = JSON.parse(event.data);
  console.log('새 알림:', notification);
};

// 알림 데이터 형식
{
  "type": "NEW_MESSAGE",
  "data": {
    "messageId": 12347,
    "subject": "새로운 메시지입니다",
    "sender": "colleague@company.com",
    "receivedAt": "2025-08-14T11:00:00Z"
  },
  "timestamp": "2025-08-14T11:00:01Z"
}
```

#### 3.12.2 알림 설정 조회

```http
GET /api/v1/notifications/settings
```

#### 3.12.3 알림 설정 업데이트

```http
PUT /api/v1/notifications/settings
```

**Request Body:**

```json
{
  "emailNotifications": true,
  "pushNotifications": true,
  "desktopNotifications": false,
  "notificationTypes": {
    "newMessage": true,
    "importantMessage": true,
    "calendarInvite": false
  }
}
```

### 3.13 관리자 API

#### 3.13.1 시스템 설정 조회

```http
GET /api/v1/admin/configs?category=mail
```

#### 3.13.2 시스템 설정 업데이트

```http
PUT /api/v1/admin/configs/{configKey}
```

#### 3.13.3 사용자 관리

```http
GET /api/v1/admin/users?status=ACTIVE&lastLoginBefore=2025-07-01
```

#### 3.13.4 메일 큐 모니터링

```http
GET /api/v1/admin/mail-queue/status
```

**Response:**

```json
{
  "success": true,
  "data": {
    "queueStatus": {
      "pendingMessages": 125,
      "processingMessages": 5,
      "failedMessages": 2,
      "completedToday": 5430
    },
    "serverStatus": {
      "smtpServer": "running",
      "pop3Server": "running",
      "imapServer": "running"
    }
  }
}
```

## 4. 인증 및 권한

### 4.1 JWT 토큰 구조

```json
{
  "header": {
    "alg": "HS256",
    "typ": "JWT"
  },
  "payload": {
    "sub": "1234567890",
    "username": "john.doe",
    "email": "john.doe@company.com",
    "roles": ["USER", "MAIL_ADMIN"],
    "permissions": ["MAIL_READ", "MAIL_WRITE", "ADMIN_READ"],
    "iat": 1723636200,
    "exp": 1723639800
  }
}
```

### 4.2 권한 체계

| 권한          | 설명           | API 접근                  |
| ------------- | -------------- | ------------------------- |
| MAIL_READ     | 메일 읽기      | GET /messages, /mailboxes |
| MAIL_WRITE    | 메일 작성/수정 | POST/PUT /messages        |
| MAIL_DELETE   | 메일 삭제      | DELETE /messages          |
| ADMIN_READ    | 관리자 읽기    | GET /admin/\*             |
| ADMIN_WRITE   | 관리자 쓰기    | POST/PUT /admin/\*        |
| SYSTEM_CONFIG | 시스템 설정    | PUT /admin/configs        |

## 5. API 제한 정책

### 5.1 Rate Limiting

| 엔드포인트 그룹 | 제한          | 시간 단위 |
| --------------- | ------------- | --------- |
| 인증 API        | 10 requests   | 1분       |
| 메일 발송 API   | 100 requests  | 1시간     |
| 검색 API        | 60 requests   | 1분       |
| 일반 API        | 1000 requests | 1분       |

### 5.2 페이지네이션 제한

- 기본 페이지 크기: 20
- 최대 페이지 크기: 100
- 최대 검색 결과: 10,000건

## 6. 오류 코드

### 6.1 HTTP 상태 코드

- `200 OK`: 성공
- `201 Created`: 리소스 생성 성공
- `400 Bad Request`: 잘못된 요청
- `401 Unauthorized`: 인증 실패
- `403 Forbidden`: 권한 없음
- `404 Not Found`: 리소스 없음
- `409 Conflict`: 리소스 충돌
- `429 Too Many Requests`: 요청 한도 초과
- `500 Internal Server Error`: 서버 오류

### 6.2 애플리케이션 오류 코드

| 코드       | 설명               |
| ---------- | ------------------ |
| AUTH_001   | 로그인 실패        |
| AUTH_002   | 토큰 만료          |
| AUTH_003   | 권한 없음          |
| MAIL_001   | 메일박스 없음      |
| MAIL_002   | 메시지 없음        |
| MAIL_003   | 첨부파일 크기 초과 |
| MAIL_004   | 수신자 주소 오류   |
| SYSTEM_001 | 시스템 점검 중     |
| QUOTA_001  | 저장 용량 초과     |

## 7. API 모니터링

### 7.1 메트릭 수집

- 요청 수 (TPS)
- 응답 시간
- 오류율
- 사용자별 API 사용량

### 7.2 로깅

- 모든 API 요청/응답 로깅
- 오류 발생 시 상세 로깅
- 성능 관련 로깅

## 8. API 테스팅

### 8.1 Swagger/OpenAPI

- API 문서 자동 생성
- 테스트 가능한 API 문서 제공
- 스키마 검증

### 8.2 예제 코드

#### JavaScript (Axios)

```javascript
// 로그인
const login = async (username, password) => {
  try {
    const response = await axios.post("/api/v1/auth/login", {
      username,
      password,
    })

    const { accessToken } = response.data.data
    localStorage.setItem("accessToken", accessToken)

    return response.data
  } catch (error) {
    console.error("Login failed:", error.response.data)
    throw error
  }
}

// 메시지 목록 조회
const getMessages = async (mailboxId, page = 1) => {
  try {
    const response = await axios.get(
      `/api/v1/mailboxes/${mailboxId}/messages?page=${page}`,
      {
        headers: {
          Authorization: `Bearer ${localStorage.getItem("accessToken")}`,
        },
      }
    )

    return response.data.data
  } catch (error) {
    console.error("Failed to get messages:", error)
    throw error
  }
}
```

#### Java (Spring WebClient)

```java
@Service
public class MailApiClient {

    private final WebClient webClient;

    public MailApiClient() {
        this.webClient = WebClient.builder()
            .baseUrl("https://mail-api.company.com/api/v1")
            .build();
    }

    public Mono<LoginResponse> login(String username, String password) {
        LoginRequest request = new LoginRequest(username, password);

        return webClient.post()
            .uri("/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .body(Mono.just(request), LoginRequest.class)
            .retrieve()
            .bodyToMono(ApiResponse.class)
            .map(response -> (LoginResponse) response.getData());
    }

    public Mono<MessageListResponse> getMessages(Long mailboxId, int page, String token) {
        return webClient.get()
            .uri("/mailboxes/{mailboxId}/messages?page={page}", mailboxId, page)
            .header("Authorization", "Bearer " + token)
            .retrieve()
            .bodyToMono(ApiResponse.class)
            .map(response -> (MessageListResponse) response.getData());
    }
}
```

---

**작성일**: 2025년 8월 14일  
**작성자**: API 설계팀  
**버전**: 1.0  
**검토**: 개발팀, 보안팀 검토 완료
