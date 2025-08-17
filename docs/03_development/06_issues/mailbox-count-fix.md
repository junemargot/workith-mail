# 메일함 개수 표시 문제 해결

## 문제 상황

### 1. 초기 문제
- **증상**: 프론트엔드 대시보드에서 모든 메일함 개수가 0으로 표시
- **발생일**: 2025-08-17
- **영향**: 사용자가 메일함별 메일 개수를 확인할 수 없음

### 2. 근본 원인
1. **필드명 불일치**: 백엔드는 `messageCount`를 사용하지만 프론트엔드는 `totalCount`를 기대
2. **실시간 계산 부재**: 메일함 개수가 데이터베이스에서 실시간으로 계산되지 않음
3. **용어 혼용**: `messageCount`와 `totalCount`가 백엔드에서 혼용되어 일관성 부족

## 해결 과정

### Phase 1: 임시 호환성 확보
**파일**: `backend/src/main/java/com/workith/mail/dto/MailboxDto.java`

```java
// 프론트엔드 호환성을 위해 totalCount 필드 추가
private Integer messageCount;
private Integer totalCount; // 프론트엔드 호환성을 위한 중복 필드

public void setMessageCount(Integer messageCount) { 
    this.messageCount = messageCount;
    this.totalCount = messageCount; // totalCount도 동일한 값으로 설정
}
```

### Phase 2: 실시간 메일 개수 계산
**파일**: `backend/src/main/java/com/workith/mail/service/MailboxService.java`

```java
/**
 * 메일함의 메시지 개수를 실시간으로 업데이트
 */
private void updateMailboxCounts(MailboxDto.Response dto) {
    // 메시지 개수 실시간 계산
    long messageCount = messageRepository.countMessagesByMailboxId(dto.getId());
    long unreadCount = messageRepository.countUnreadMessagesByMailboxId(dto.getId());
    
    dto.setMessageCount((int) messageCount);
    dto.setTotalCount((int) messageCount);
    dto.setUnreadCount((int) unreadCount);
    
    // 재귀적으로 하위 메일함도 업데이트
    if (dto.getChildren() != null) {
        for (MailboxDto.Response child : dto.getChildren()) {
            updateMailboxCounts(child);
        }
    }
}
```

### Phase 3: 용어 통일 (messageCount → totalCount)

#### 1. 엔티티 수정
**파일**: `backend/src/main/java/com/workith/mail/domain/entity/Mailbox.java`

```java
// Before
@Column(name = "message_count", nullable = false)
private Integer messageCount = 0;

// After
@Column(name = "total_count", nullable = false)
private Integer totalCount = 0;
```

#### 2. 데이터베이스 마이그레이션
**파일**: `backend/src/main/resources/db/migration/V8__Rename_message_count_to_total_count.sql`

```sql
-- 메일함 테이블의 message_count를 total_count로 변경
ALTER TABLE mailboxes 
RENAME COLUMN message_count TO total_count;

-- 트리거 함수 업데이트
CREATE OR REPLACE FUNCTION update_mailbox_message_count()
RETURNS TRIGGER AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        UPDATE mailboxes 
        SET total_count = total_count + 1
        WHERE id = NEW.mailbox_id;
    ELSIF TG_OP = 'DELETE' THEN
        UPDATE mailboxes 
        SET total_count = total_count - 1
        WHERE id = OLD.mailbox_id;
    ELSIF TG_OP = 'UPDATE' AND OLD.mailbox_id != NEW.mailbox_id THEN
        UPDATE mailboxes 
        SET total_count = total_count - 1
        WHERE id = OLD.mailbox_id;
        UPDATE mailboxes 
        SET total_count = total_count + 1
        WHERE id = NEW.mailbox_id;
    END IF;
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;
```

#### 3. DTO 통일
**파일**: `backend/src/main/java/com/workith/mail/dto/MailboxDto.java`

```java
public static class Response {
    // messageCount 필드 제거
    private Integer totalCount;  // 통일된 필드명
    private Integer unreadCount;
    
    // getter/setter는 totalCount만 사용
    public Integer getTotalCount() { return totalCount; }
    public void setTotalCount(Integer totalCount) { 
        this.totalCount = totalCount;
    }
}
```

## 테스트 검증

### 1. 테스트 데이터 생성
```bash
# Mock 로그인
TOKEN=$(curl -X POST "http://localhost:8082/api/v1/auth/mock-login" \
  -H "Content-Type: application/json" \
  -d '{"email": "test@workith.com", "name": "테스트 사용자"}' | jq -r '.data.accessToken')

# 테스트 메일 생성
curl -X POST "http://localhost:8082/api/v1/messages" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "toAddresses": ["test@workith.com"],
    "subject": "테스트 메일",
    "bodyText": "테스트 내용"
  }'
```

### 2. 휴지통으로 메일 이동
```bash
# 메일을 휴지통으로 이동 (PATCH 메서드 사용)
curl -X PATCH "http://localhost:8082/api/v1/messages/${MESSAGE_ID}/move?targetMailboxId=${TRASH_ID}" \
  -H "Authorization: Bearer $TOKEN"
```

### 3. 결과 확인
```bash
# 메일함 개수 확인
curl -X GET "http://localhost:8082/api/v1/mailboxes" \
  -H "Authorization: Bearer $TOKEN" | jq '.data[] | {name, totalCount, unreadCount}'
```

**예상 결과**:
```json
{
  "name": "받은메일함",
  "totalCount": 0,
  "unreadCount": 0
}
{
  "name": "보낸메일함",
  "totalCount": 1,
  "unreadCount": 0
}
{
  "name": "휴지통",
  "totalCount": 2,
  "unreadCount": 0
}
```

## 주요 변경 파일 목록

### 백엔드
1. `domain/entity/Mailbox.java` - 엔티티 필드명 변경
2. `dto/MailboxDto.java` - DTO 필드 통일
3. `service/MailboxService.java` - 실시간 개수 계산 로직
4. `service/MessageService.java` - 메일 이동 로직 검증
5. `repository/MailboxRepository.java` - JPQL 쿼리 수정
6. `controller/MailboxController.java` - Swagger 예제 수정
7. `db/migration/V8__Rename_message_count_to_total_count.sql` - DB 마이그레이션

### 프론트엔드
- `stores/mailStore.ts` - 이미 totalCount 사용 중 (변경 없음)
- `types/generated/models.ts` - 이미 totalCount 정의됨 (변경 없음)

## 교훈 및 개선사항

### 1. API 설계 원칙
- **일관된 명명 규칙**: 프론트엔드와 백엔드 간 필드명을 처음부터 일치시켜야 함
- **명확한 용어 선택**: `totalCount`가 `messageCount`보다 범용적이고 명확함

### 2. 데이터 일관성
- **실시간 계산 vs 캐싱**: 메일함 개수는 실시간 계산이 정확성 보장
- **트리거 활용**: 데이터베이스 트리거로 개수 자동 업데이트 가능

### 3. 마이그레이션 전략
- **단계적 접근**: 
  1. 먼저 호환성 레이어 추가
  2. 기능 검증
  3. 완전한 통일로 리팩토링
- **Flyway 활용**: 데이터베이스 스키마 변경을 안전하게 관리

## 향후 고려사항

1. **성능 최적화**
   - 메일이 많은 경우 실시간 COUNT 쿼리가 느릴 수 있음
   - Redis 캐싱 또는 데이터베이스 트리거 기반 카운터 고려

2. **일관성 검증**
   - 주기적으로 캐시된 개수와 실제 개수 비교
   - 불일치 시 자동 보정 메커니즘

3. **모니터링**
   - 메일함 개수 조회 API 응답 시간 모니터링
   - 성능 저하 시 알림 설정

## 참고 자료

- [Spring Data JPA Count Queries](https://docs.spring.io/spring-data/jpa/docs/current/reference/html/#repositories.query-methods.query-creation)
- [PostgreSQL Triggers](https://www.postgresql.org/docs/current/sql-createtrigger.html)
- [Flyway Migration Best Practices](https://flywaydb.org/documentation/bestpractices)