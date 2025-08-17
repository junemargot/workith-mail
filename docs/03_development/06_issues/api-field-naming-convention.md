# API 필드 명명 규칙 가이드

## 개요
프론트엔드와 백엔드 간 API 통신 시 필드명 일관성을 유지하기 위한 가이드라인입니다.

## 문제 배경
- **발견일**: 2025-08-17
- **문제**: 백엔드는 `messageCount`를 사용하지만 프론트엔드는 `totalCount`를 기대
- **영향**: API 응답 파싱 오류, 데이터 표시 문제

## 명명 규칙 표준

### 1. 개수 관련 필드

| 용도 | 표준 필드명 | 설명 | 예시 |
|------|------------|------|------|
| 전체 개수 | `totalCount` | 특정 엔티티의 총 개수 | 메일 총 개수 |
| 읽지 않은 개수 | `unreadCount` | 읽지 않은 항목 개수 | 읽지 않은 메일 |
| 페이지 크기 | `size` | 페이지당 항목 수 | 20 |
| 전체 요소 수 | `totalElements` | 페이징된 전체 요소 수 | 100 |
| 전체 페이지 수 | `totalPages` | 총 페이지 수 | 5 |

**잘못된 예**:
```json
{
  "messageCount": 10,     // ❌ 특정 도메인 용어
  "message_count": 10,    // ❌ snake_case
  "msgCnt": 10           // ❌ 축약어
}
```

**올바른 예**:
```json
{
  "totalCount": 10,       // ✅ 범용적이고 명확
  "unreadCount": 3        // ✅ 의미가 명확
}
```

### 2. 날짜/시간 필드

| 용도 | 표준 필드명 | 형식 |
|------|------------|------|
| 생성 시간 | `createdAt` | ISO 8601 |
| 수정 시간 | `updatedAt` | ISO 8601 |
| 삭제 시간 | `deletedAt` | ISO 8601 |
| 발송 시간 | `sentAt` | ISO 8601 |
| 수신 시간 | `receivedAt` | ISO 8601 |

### 3. 상태 관련 필드

| 용도 | 표준 필드명 | 타입 |
|------|------------|------|
| 활성 여부 | `isActive` | boolean |
| 읽음 여부 | `isRead` | boolean |
| 삭제 여부 | `isDeleted` | boolean |
| 중요 표시 | `isStarred` | boolean |
| 첨부파일 여부 | `hasAttachments` | boolean |

### 4. ID 필드

| 용도 | 표준 필드명 | 설명 |
|------|------------|------|
| 기본 ID | `id` | 엔티티의 고유 식별자 |
| 사용자 ID | `userId` | 사용자 참조 |
| 부모 ID | `parentId` | 계층 구조의 부모 참조 |
| 관련 ID 목록 | `{entity}Ids` | 관련 엔티티 ID 배열 |

## 구현 전략

### 1. DTO 설계
```java
public class MailboxDto {
    public static class Response {
        private UUID id;
        private String name;
        private Integer totalCount;    // ✅ 표준 필드명
        private Integer unreadCount;   // ✅ 표준 필드명
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }
}
```

### 2. 엔티티 매핑
```java
@Entity
public class Mailbox {
    @Column(name = "total_count")  // DB는 snake_case
    private Integer totalCount;     // Java는 camelCase
    
    @Column(name = "unread_count")
    private Integer unreadCount;
}
```

### 3. API 응답 예시
```json
{
  "success": true,
  "data": {
    "id": "550e8400-e29b-41d4-a716",
    "name": "받은메일함",
    "type": "INBOX",
    "totalCount": 25,
    "unreadCount": 5,
    "createdAt": "2025-08-17T10:30:00Z",
    "updatedAt": "2025-08-17T11:45:00Z"
  }
}
```

## 마이그레이션 가이드

### 기존 API 변경 시
1. **호환성 레이어 추가** (Phase 1)
   ```java
   public void setMessageCount(Integer count) {
       this.messageCount = count;
       this.totalCount = count;  // 임시 중복
   }
   ```

2. **프론트엔드 수정** (Phase 2)
   - 새 필드명으로 마이그레이션

3. **레거시 필드 제거** (Phase 3)
   - Deprecation 공지 후 제거

## 검증 체크리스트

- [ ] 프론트엔드 타입 정의와 백엔드 DTO 필드명 일치
- [ ] OpenAPI 스펙 문서 업데이트
- [ ] 데이터베이스 컬럼명 매핑 확인
- [ ] API 응답 예제 검증
- [ ] 통합 테스트 통과

## 도구 및 자동화

### 1. OpenAPI Generator
```yaml
# openapi-generator-config.yml
propertyNaming: camelCase
modelPropertyNaming: camelCase
```

### 2. ESLint 규칙
```javascript
// .eslintrc.js
rules: {
  'naming-convention': [
    'error',
    {
      selector: 'property',
      format: ['camelCase']
    }
  ]
}
```

### 3. 백엔드 Validation
```java
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class ApiResponse {
    // JSON은 snake_case, Java는 camelCase
}
```

## 참고 자료

- [Google JSON Style Guide](https://google.github.io/styleguide/jsoncstyleguide.xml)
- [REST API Naming Conventions](https://restfulapi.net/resource-naming/)
- [OpenAPI Specification](https://swagger.io/specification/)