#!/bin/bash

# AWS SES 메일 테스트 스크립트
# 사용법: ./test-ses-mail.sh

set -e

# 색상 정의
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# 설정
API_BASE_URL="https://dev.workith.com/api/v1"
TEST_FROM_EMAIL="dev@workith.com"
TEST_TO_EMAIL="joonsung.um@gmail.com"
AWS_REGION="ap-northeast-2"

echo -e "${GREEN}=== AWS SES 메일 테스트 시작 ===${NC}"

# 1. 이메일 주소 검증 상태 확인
echo -e "\n${YELLOW}1. 이메일 주소 검증 상태 확인${NC}"
aws ses list-identities --region $AWS_REGION

# 2. 발송 통계 확인
echo -e "\n${YELLOW}2. 현재 발송 통계${NC}"
aws ses get-send-statistics --region $AWS_REGION

# 3. 발송 할당량 확인
echo -e "\n${YELLOW}3. 발송 할당량 확인${NC}"
aws ses get-send-quota --region $AWS_REGION

# 4. API를 통한 메일 발송 테스트
echo -e "\n${YELLOW}4. API를 통한 메일 발송 테스트${NC}"

# JWT 토큰 필요 (실제 토큰으로 교체)
JWT_TOKEN="${JWT_TOKEN:-your_jwt_token_here}"

# 단순 텍스트 메일 발송
echo -e "${GREEN}테스트 1: 단순 텍스트 메일${NC}"
curl -X POST "$API_BASE_URL/messages" \
  -H "Authorization: Bearer $JWT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "to": ["'$TEST_TO_EMAIL'"],
    "subject": "[테스트] AWS SES 단순 메일",
    "body": "AWS SES를 통한 메일 발송 테스트입니다.\n\n발송 시간: '$(date)'"
  }' | jq .

sleep 2

# HTML 메일 발송
echo -e "${GREEN}테스트 2: HTML 메일${NC}"
curl -X POST "$API_BASE_URL/messages" \
  -H "Authorization: Bearer $JWT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "to": ["'$TEST_TO_EMAIL'"],
    "subject": "[테스트] AWS SES HTML 메일",
    "htmlBody": "<html><body><h1>AWS SES HTML 메일 테스트</h1><p>발송 시간: '$(date)'</p></body></html>"
  }' | jq .

sleep 2

# 첨부파일 포함 메일 (MinIO 연동)
echo -e "${GREEN}테스트 3: 첨부파일 포함 메일${NC}"
# 먼저 파일 업로드
TEST_FILE="/tmp/test-attachment.txt"
echo "테스트 첨부파일 내용" > $TEST_FILE

# 파일 업로드 API 호출
UPLOAD_RESPONSE=$(curl -X POST "$API_BASE_URL/attachments/upload" \
  -H "Authorization: Bearer $JWT_TOKEN" \
  -F "file=@$TEST_FILE")

ATTACHMENT_ID=$(echo $UPLOAD_RESPONSE | jq -r '.id')

# 첨부파일 포함 메일 발송
curl -X POST "$API_BASE_URL/messages" \
  -H "Authorization: Bearer $JWT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "to": ["'$TEST_TO_EMAIL'"],
    "subject": "[테스트] 첨부파일 포함 메일",
    "body": "첨부파일이 포함된 테스트 메일입니다.",
    "attachmentIds": ["'$ATTACHMENT_ID'"]
  }' | jq .

# 5. CloudWatch 로그 확인
echo -e "\n${YELLOW}5. CloudWatch 로그 확인${NC}"
aws logs tail /aws/ses/workith-mail-dev --follow --since 5m --region $AWS_REGION &
LOG_PID=$!

sleep 10
kill $LOG_PID 2>/dev/null || true

# 6. 발송 결과 확인
echo -e "\n${YELLOW}6. 발송 결과 확인${NC}"
aws ses get-send-statistics --region $AWS_REGION

echo -e "\n${GREEN}=== 테스트 완료 ===${NC}"
echo -e "${YELLOW}주의사항:${NC}"
echo "1. Sandbox 모드에서는 검증된 이메일로만 발송 가능"
echo "2. 일일 200개, 초당 1개 제한"
echo "3. 수신 확인은 검증된 이메일 계정에서 확인"