#!/bin/bash

# API를 통한 메일 발송 테스트
# 백엔드가 실행 중일 때 사용

set -e

# 색상 정의
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

echo -e "${GREEN}=== Workith Mail API 메일 발송 테스트 ===${NC}"
echo ""

# 1. 백엔드 상태 확인
echo -e "${YELLOW}1. 백엔드 상태 확인${NC}"
if curl -s http://localhost:8082/actuator/health > /dev/null 2>&1; then
    echo -e "${GREEN}✓ 백엔드 실행 중${NC}"
else
    echo -e "${RED}✗ 백엔드가 실행되지 않음${NC}"
    echo "먼저 백엔드를 시작해주세요: cd backend && ./gradlew bootRun"
    exit 1
fi

# 2. Mock 로그인으로 JWT 토큰 획득
echo -e "${YELLOW}2. Mock 로그인으로 JWT 토큰 획득${NC}"
LOGIN_RESPONSE=$(curl -s -X POST http://localhost:8082/api/v1/auth/mock-login \
    -H "Content-Type: application/json" \
    -d '{"email": "test@workith.com", "name": "Test User"}')

TOKEN=$(echo $LOGIN_RESPONSE | jq -r '.token // .accessToken // .data.token // .data.accessToken // empty')

if [ -z "$TOKEN" ]; then
    echo -e "${RED}✗ 토큰 획득 실패${NC}"
    echo "응답: $LOGIN_RESPONSE"
    exit 1
fi

echo -e "${GREEN}✓ JWT 토큰 획득 성공${NC}"
echo "토큰: ${TOKEN:0:50}..."

# 3. 메일 발송 테스트
echo -e "${YELLOW}3. 메일 발송 API 호출${NC}"

# 현재 시간
TIMESTAMP=$(date +"%Y-%m-%d %H:%M:%S")

# 메일 데이터
MAIL_DATA=$(cat <<EOF
{
    "toAddresses": ["joonsung.um@gmail.com"],
    "subject": "AWS SES API 테스트 - $TIMESTAMP",
    "bodyText": "이 메일은 Workith Mail API를 통해 AWS SES로 발송된 테스트 메일입니다.\n\n발송 시간: $TIMESTAMP\n\n정상적으로 메일이 도착했다면 API와 AWS SES 통합이 성공적으로 작동하고 있습니다.",
    "bodyHtml": "<html><body><h2>AWS SES API 테스트</h2><p>이 메일은 <strong>Workith Mail API</strong>를 통해 <strong>AWS SES</strong>로 발송된 테스트 메일입니다.</p><p>발송 시간: $TIMESTAMP</p><p style='color: green;'>✓ 정상적으로 메일이 도착했다면 API와 AWS SES 통합이 성공적으로 작동하고 있습니다.</p></body></html>"
}
EOF
)

echo "발송할 메일 정보:"
echo "$MAIL_DATA" | jq '.'

# API 호출
SEND_RESPONSE=$(curl -s -X POST http://localhost:8082/api/v1/messages/send \
    -H "Authorization: Bearer $TOKEN" \
    -H "Content-Type: application/json" \
    -d "$MAIL_DATA")

echo ""
echo "API 응답:"
echo "$SEND_RESPONSE" | jq '.' || echo "$SEND_RESPONSE"

# 4. 결과 확인
if echo "$SEND_RESPONSE" | grep -q "success\|성공\|true\|200"; then
    echo -e "${GREEN}✓ 메일 발송 API 호출 성공${NC}"
else
    echo -e "${YELLOW}⚠ API 응답을 확인해주세요${NC}"
fi

# 5. 백엔드 로그 확인
echo ""
echo -e "${YELLOW}4. 백엔드 로그 확인 (최근 10줄)${NC}"
if [ -f logs/backend.log ]; then
    grep -E "SES|메일|EmailService|MessageService" logs/backend.log | tail -10 || echo "관련 로그 없음"
else
    echo "로그 파일이 없습니다. 백엔드 콘솔을 확인해주세요."
fi

# 6. AWS SES 통계 확인
echo ""
echo -e "${YELLOW}5. AWS SES 발송 통계 확인${NC}"
aws ses get-send-quota --region ap-northeast-2 | jq '.'

# 7. Gmail 확인 안내
echo ""
echo -e "${BLUE}=== Gmail에서 확인하기 ===${NC}"
echo "1. Gmail 열기: https://mail.google.com"
echo "2. 받은편지함 확인"
echo "3. 스팸함도 확인 (중요!)"
echo "4. 검색어: subject:\"AWS SES API 테스트\""
echo ""
echo -e "${GREEN}테스트 완료!${NC}"