#!/bin/bash

# 이메일 검증 스크립트
# 사용법: ./verify-emails.sh [이메일주소]
# 예시: ./verify-emails.sh user@example.com

set -e

echo "=== AWS SES 이메일 검증 스크립트 ==="
echo ""

# 색상 정의
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

# 파라미터로 이메일 주소 받기 (없으면 기본값 사용)
if [ $# -eq 0 ]; then
    # 파라미터가 없으면 입력 요청
    echo -e "${YELLOW}검증할 이메일 주소를 입력하세요:${NC}"
    read -r YOUR_EMAIL
    
    # 입력이 없으면 종료
    if [ -z "$YOUR_EMAIL" ]; then
        echo -e "${RED}이메일 주소가 입력되지 않았습니다.${NC}"
        echo "사용법: $0 [이메일주소]"
        echo "예시: $0 user@example.com"
        exit 1
    fi
else
    # 파라미터로 받은 이메일 사용
    YOUR_EMAIL="$1"
fi

# 이메일 형식 간단 검증
if [[ ! "$YOUR_EMAIL" =~ ^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$ ]]; then
    echo -e "${RED}올바른 이메일 형식이 아닙니다: $YOUR_EMAIL${NC}"
    exit 1
fi

echo -e "${YELLOW}검증할 이메일 주소: $YOUR_EMAIL${NC}"
echo ""

# 1. 이메일 검증 요청
echo -e "${GREEN}1. 이메일 검증 요청 전송...${NC}"
aws ses verify-email-identity \
  --email-address "$YOUR_EMAIL" \
  --region ap-northeast-2

echo -e "${GREEN}✅ 검증 이메일이 발송되었습니다!${NC}"
echo ""

echo -e "${YELLOW}📧 다음 단계:${NC}"
echo "1. $YOUR_EMAIL 메일함을 확인하세요"
echo "2. AWS SES에서 보낸 검증 메일을 찾으세요"
echo "3. 메일 내 검증 링크를 클릭하세요"
echo "4. 스팸함도 확인해주세요!"
echo ""

# 2. 현재 검증 상태 확인
echo -e "${GREEN}2. 현재 검증된 이메일 목록:${NC}"
aws ses list-identities --region ap-northeast-2 | jq -r '.Identities[]'
echo ""

# 3. 검증 상태 확인 함수
check_verification() {
    echo -e "${YELLOW}검증 상태를 확인하려면 Enter를 누르세요...${NC}"
    read -r
    
    echo -e "${GREEN}검증 상태 확인 중...${NC}"
    VERIFICATION_STATUS=$(aws ses get-identity-verification-attributes \
        --identities "$YOUR_EMAIL" \
        --region ap-northeast-2 \
        --query "VerificationAttributes.\"$YOUR_EMAIL\".VerificationStatus" \
        --output text)
    
    if [ "$VERIFICATION_STATUS" == "Success" ]; then
        echo -e "${GREEN}✅ 이메일이 성공적으로 검증되었습니다!${NC}"
        return 0
    else
        echo -e "${RED}❌ 아직 검증되지 않았습니다. 상태: $VERIFICATION_STATUS${NC}"
        return 1
    fi
}

# 4. 검증 완료 대기
echo -e "${YELLOW}검증 링크를 클릭한 후...${NC}"
while ! check_verification; do
    echo -e "${YELLOW}다시 확인하려면 Enter를 누르세요 (종료: Ctrl+C)${NC}"
done

# 5. 테스트 메일 발송
echo ""
echo -e "${GREEN}5. 테스트 메일 발송${NC}"
aws ses send-email \
    --from "$YOUR_EMAIL" \
    --to "$YOUR_EMAIL" \
    --subject "[테스트] AWS SES 검증 성공!" \
    --text "축하합니다! AWS SES 이메일 검증이 완료되었습니다. 발송 시간: $(date)" \
    --region ap-northeast-2

echo -e "${GREEN}✅ 테스트 메일이 발송되었습니다!${NC}"
echo ""

# 6. 발송 통계 확인
echo -e "${GREEN}6. 발송 통계:${NC}"
aws ses get-send-quota --region ap-northeast-2 | jq '.'

echo ""
echo -e "${GREEN}=== 설정 완료! ===${NC}"
echo -e "${YELLOW}이제 다음 테스트를 진행할 수 있습니다:${NC}"
echo "1. ./scripts/test-ses-mail.sh 실행"
echo "2. Postman Collection 사용"
echo "3. API 엔드포인트 테스트"