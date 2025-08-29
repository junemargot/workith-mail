#!/bin/bash

# Workith 도메인 마이그레이션 테스트 스크립트
# 작성일: 2025-01-21
# 목적: Gmail에서 wrkth.in 도메인으로의 변환 테스트

set -e

YELLOW='\033[1;33m'
GREEN='\033[0;32m'
RED='\033[0;31m'
NC='\033[0m' # No Color

API_BASE="http://localhost:8080/api/v1"
DB_CONTAINER="09a9661637f7"  # PostgreSQL 컨테이너 ID

echo -e "${YELLOW}==================================================${NC}"
echo -e "${YELLOW}   Workith 도메인 마이그레이션 테스트 시작${NC}"
echo -e "${YELLOW}==================================================${NC}"
echo ""

# 1. 데이터베이스 연결 테스트
echo -e "${YELLOW}1. 데이터베이스 연결 테스트...${NC}"
if docker exec $DB_CONTAINER psql -U mail_user -d mail_db -c "SELECT 1" > /dev/null 2>&1; then
    echo -e "${GREEN}✓ 데이터베이스 연결 성공${NC}"
else
    echo -e "${RED}✗ 데이터베이스 연결 실패${NC}"
    exit 1
fi
echo ""

# 2. 기존 Gmail 사용자 확인
echo -e "${YELLOW}2. 기존 Gmail 사용자 확인...${NC}"
GMAIL_USERS=$(docker exec $DB_CONTAINER psql -U mail_user -d mail_db -t -c \
    "SELECT COUNT(*) FROM users WHERE email LIKE '%@gmail.com' OR email LIKE '%@googlemail.com'" | tr -d ' ')
echo "Gmail 도메인 사용자 수: $GMAIL_USERS"
echo ""

# 3. Workith 도메인 사용자 확인
echo -e "${YELLOW}3. Workith 도메인 사용자 확인...${NC}"
WORKITH_USERS=$(docker exec $DB_CONTAINER psql -U mail_user -d mail_db -t -c \
    "SELECT COUNT(*) FROM users WHERE email LIKE '%@wrkth.in'" | tr -d ' ')
echo "Workith 도메인 사용자 수: $WORKITH_USERS"
echo ""

# 4. Spring Boot 서버 상태 확인
echo -e "${YELLOW}4. Spring Boot 서버 상태 확인...${NC}"
if curl -s -o /dev/null -w "%{http_code}" http://localhost:8080/actuator/health | grep -q "200"; then
    echo -e "${GREEN}✓ Spring Boot 서버 정상 작동${NC}"
else
    echo -e "${RED}✗ Spring Boot 서버 응답 없음${NC}"
    echo "서버를 시작해주세요: cd backend && ./gradlew bootRun --args='--spring.profiles.active=smtp'"
fi
echo ""

# 5. OAuth 로그인 시뮬레이션 테스트 (실제 로그인은 브라우저에서)
echo -e "${YELLOW}5. OAuth 로그인 후 이메일 변환 확인 방법:${NC}"
echo "1) 브라우저에서 http://localhost:3001 접속"
echo "2) Google OAuth로 로그인"
echo "3) 로그인 후 사용자 정보 확인:"
echo "   - 프로필에서 이메일이 @wrkth.in으로 표시되는지 확인"
echo ""

# 6. 메일 발송 테스트 준비
echo -e "${YELLOW}6. 메일 발송 테스트 (수동):${NC}"
echo "로그인 후 메일 작성 화면에서:"
echo "  - 발신자 주소가 자동으로 @wrkth.in으로 설정되는지 확인"
echo "  - 메일 발송 후 MailHog (http://localhost:8025)에서 확인"
echo ""

# 7. 데이터베이스 마이그레이션 스크립트 실행 옵션
echo -e "${YELLOW}7. 데이터베이스 마이그레이션 (선택사항):${NC}"
echo "기존 Gmail 사용자를 wrkth.in으로 변환하려면:"
echo "  docker exec -it $DB_CONTAINER psql -U mail_user -d mail_db -f /sql/migrate_gmail_to_workith.sql"
echo ""
echo "주의: 마이그레이션 전 백업을 권장합니다!"
echo "  docker exec -it $DB_CONTAINER pg_dump -U mail_user mail_db > backup_$(date +%Y%m%d_%H%M%S).sql"
echo ""

# 8. Postfix 설정 확인
echo -e "${YELLOW}8. Postfix 설정 확인...${NC}"
if docker ps | grep -q postfix; then
    echo -e "${GREEN}✓ Postfix 컨테이너 실행 중${NC}"
    docker exec postfix postconf | grep -E "mydomain|virtual_alias" || true
else
    echo -e "${YELLOW}! Postfix 컨테이너가 실행되지 않음 (SMTP 모드에서는 정상)${NC}"
fi
echo ""

# 9. 테스트 결과 요약
echo -e "${YELLOW}==================================================${NC}"
echo -e "${YELLOW}   테스트 결과 요약${NC}"
echo -e "${YELLOW}==================================================${NC}"

if [ "$GMAIL_USERS" -gt 0 ] && [ "$WORKITH_USERS" -eq 0 ]; then
    echo -e "${YELLOW}상태: 마이그레이션 필요${NC}"
    echo "  - Gmail 사용자: $GMAIL_USERS명"
    echo "  - Workith 사용자: $WORKITH_USERS명"
    echo "  - 권장: 마이그레이션 스크립트 실행"
elif [ "$GMAIL_USERS" -eq 0 ] && [ "$WORKITH_USERS" -gt 0 ]; then
    echo -e "${GREEN}상태: 마이그레이션 완료${NC}"
    echo "  - 모든 사용자가 wrkth.in 도메인 사용 중"
else
    echo -e "${YELLOW}상태: 혼합 상태${NC}"
    echo "  - Gmail 사용자: $GMAIL_USERS명"
    echo "  - Workith 사용자: $WORKITH_USERS명"
fi

echo ""
echo -e "${GREEN}테스트 스크립트 완료!${NC}"