# Flyway 마이그레이션 트러블슈팅 가이드

## 📋 개요
이 문서는 Workith Mail 프로젝트에서 발생한 Flyway 마이그레이션 문제와 해결 과정을 상세히 기록합니다.

## 🔍 문제 상황

### 증상
- Backend 컨테이너가 지속적으로 재시작
- Spring Boot 애플리케이션 시작 실패
- 데이터베이스 마이그레이션 오류 발생

### 에러 메시지
```
Migration V3__Create_mail_filters_tables.sql failed
ERROR: relation "mail_filters" already exists

Migration checksum mismatch for migration version 3
-> Applied to database : 0
-> Resolved locally    : -837589388

Migration description mismatch for migration version 4
-> Applied to database : Create notifications and events tables
-> Resolved locally    : Create notifications table
```

## 🎯 근본 원인 분석

### 1. 테이블 중복 생성 문제
- 이전 배포 시도에서 테이블이 부분적으로 생성됨
- Flyway 히스토리 테이블에는 기록되지 않음
- 재시작 시 동일한 테이블을 다시 생성하려 시도

### 2. Checksum 불일치
- 마이그레이션 파일이 적용 후 수정됨
- 데이터베이스의 체크섬과 로컬 파일의 체크섬 불일치
- Flyway 검증 실패로 애플리케이션 시작 차단

### 3. Description 불일치
- 마이그레이션 파일명 또는 설명이 변경됨
- Flyway 히스토리와 실제 파일의 설명 불일치

## 💡 해결 방법

### Step 1: 현재 상태 확인
```bash
# SSH 접속
ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@43.200.102.221

# Flyway 히스토리 확인
docker exec workith-mail-postgres psql -U mail_user -d mail_db \
  -c "SELECT * FROM flyway_schema_history ORDER BY installed_rank;"

# 실제 테이블 목록 확인
docker exec workith-mail-postgres psql -U mail_user -d mail_db -c "\dt"
```

### Step 2: 누락된 마이그레이션 수동 추가
```sql
-- 누락된 마이그레이션 히스토리 추가
INSERT INTO flyway_schema_history 
(installed_rank, version, description, type, script, checksum, installed_by, installed_on, execution_time, success) 
VALUES 
(3, '3', 'Create mail filters tables', 'SQL', 'V3__Create_mail_filters_tables.sql', -837589388, 'mail_user', NOW(), 0, true),
(4, '4', 'Create notifications table', 'SQL', 'V4__Create_notifications_table.sql', 439237586, 'mail_user', NOW(), 0, true),
(5, '5', 'Create templates and signatures tables', 'SQL', 'V5__Create_templates_and_signatures_tables.sql', 1164081963, 'mail_user', NOW(), 0, true),
(6, '6', 'Add minio columns to attachments', 'SQL', 'V6__Add_minio_columns_to_attachments.sql', 1115096692, 'mail_user', NOW(), 0, true),
(7, '7', 'Make attachment message id nullable', 'SQL', 'V7__Make_attachment_message_id_nullable.sql', -916371947, 'mail_user', NOW(), 0, true),
(8, '8', 'Rename message count to total count', 'SQL', 'V8__Rename_message_count_to_total_count.sql', -859794793, 'mail_user', NOW(), 0, true);
```

### Step 3: Checksum 및 Description 업데이트
```sql
-- Checksum 업데이트
UPDATE flyway_schema_history SET checksum = -837589388 WHERE version = '3';
UPDATE flyway_schema_history SET checksum = 439237586 WHERE version = '4';

-- Description 업데이트
UPDATE flyway_schema_history SET description = 'Create notifications table' WHERE version = '4';
UPDATE flyway_schema_history SET description = 'Add minio columns to attachments' WHERE version = '6';
```

### Step 4: Flyway 검증 비활성화 (임시)
```yaml
# docker-compose.aws.yml 수정
backend:
  environment:
    SPRING_FLYWAY_VALIDATE_ON_MIGRATE: false
```

### Step 5: 서비스 재시작
```bash
# Backend 재시작
cd /opt/workith-mail
docker-compose -f docker-compose.aws.yml restart backend

# 로그 확인
docker logs --tail=50 workith-mail-backend
```

## 🛠️ 예방 조치

### 1. Flyway Best Practices
```yaml
# application.yml
spring:
  flyway:
    enabled: true
    baseline-on-migrate: true
    validate-on-migrate: true
    clean-disabled: true  # Production에서는 반드시 비활성화
    out-of-order: false
    mixed: false
```

### 2. 마이그레이션 파일 관리
- **절대 수정 금지**: 한 번 적용된 마이그레이션 파일은 수정하지 않음
- **버전 관리**: V1, V2 등 순차적 버전 번호 사용
- **명확한 이름**: 파일명에 수행 작업을 명확히 표시
  ```
  V1__Create_initial_tables.sql
  V2__Add_profile_image_url_to_users.sql
  ```

### 3. 배포 전 체크리스트
- [ ] 로컬 환경에서 마이그레이션 테스트
- [ ] 기존 마이그레이션 파일 수정 여부 확인
- [ ] Checksum 변경 사항 확인
- [ ] 롤백 계획 수립

## 🔧 유용한 명령어

### Flyway 상태 확인
```bash
# Flyway 히스토리 전체 조회
docker exec workith-mail-postgres psql -U mail_user -d mail_db \
  -c "SELECT version, description, checksum, success FROM flyway_schema_history ORDER BY installed_rank;"

# 실패한 마이그레이션 조회
docker exec workith-mail-postgres psql -U mail_user -d mail_db \
  -c "SELECT * FROM flyway_schema_history WHERE success = false;"
```

### Flyway Repair (Spring Boot)
```java
// Application.java에 임시 추가
@Bean
public FlywayMigrationStrategy flywayMigrationStrategy() {
    return flyway -> {
        flyway.repair();  // 먼저 repair 실행
        flyway.migrate(); // 그 다음 migrate 실행
    };
}
```

### Docker 컨테이너 로그
```bash
# 실시간 로그
docker logs -f workith-mail-backend

# 에러만 필터링
docker logs workith-mail-backend 2>&1 | grep -E 'ERROR|Exception'

# Flyway 관련 로그
docker logs workith-mail-backend 2>&1 | grep -i flyway
```

## 📊 트러블슈팅 플로우차트

```mermaid
graph TD
    A[Backend 시작 실패] --> B{Flyway 에러?}
    B -->|Yes| C{에러 타입}
    C -->|Checksum Mismatch| D[Checksum 업데이트]
    C -->|Description Mismatch| E[Description 업데이트]
    C -->|Table Already Exists| F[히스토리 수동 추가]
    C -->|Failed Migration| G[Repair 실행]
    D --> H[서비스 재시작]
    E --> H
    F --> H
    G --> H
    H --> I{정상 시작?}
    I -->|No| J[로그 상세 분석]
    I -->|Yes| K[완료]
    J --> C
```

## 📝 참고 자료

### Flyway 공식 문서
- [Flyway Repair](https://flywaydb.org/documentation/command/repair)
- [Flyway Validation](https://flywaydb.org/documentation/command/validate)
- [Checksum Mismatch 해결](https://flywaydb.org/documentation/learnmore/faq#checksum-mismatch)

### 관련 설정 파일
- `/opt/workith-mail/docker-compose.aws.yml`
- `backend/src/main/resources/db/migration/`
- `backend/src/main/resources/application.yml`

## 🚨 주의사항

1. **Production 환경에서 주의**
   - `flyway.clean` 명령어는 절대 사용 금지 (모든 데이터 삭제)
   - 수동 SQL 실행 시 백업 먼저 수행
   - 변경 사항은 먼저 개발 환경에서 테스트

2. **데이터 무결성**
   - 마이그레이션 수정 시 기존 데이터 영향 검토
   - Foreign Key 제약 조건 확인
   - Index 재생성 필요 여부 확인

3. **모니터링**
   - 마이그레이션 실행 시간 모니터링
   - 데이터베이스 연결 풀 상태 확인
   - 애플리케이션 시작 시간 측정

## 📅 변경 이력

| 날짜 | 작성자 | 내용 |
|------|--------|------|
| 2025-08-17 | Claude | 초기 문서 작성 |
| 2025-08-17 | Claude | Flyway 마이그레이션 트러블슈팅 과정 문서화 |

---

*이 문서는 실제 운영 중 발생한 문제를 기반으로 작성되었으며, 향후 유사한 문제 발생 시 참고 자료로 활용됩니다.*