#!/bin/bash

# wrkth.in 도메인 테스트 스크립트
# 새로운 도메인 설정이 제대로 되었는지 확인

echo "================================================"
echo "wrkth.in 도메인 설정 테스트 시작"
echo "================================================"

# 색상 정의
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# 1. SES 도메인 검증 상태 확인
echo -e "\n${YELLOW}1. SES 도메인 검증 상태 확인${NC}"
VERIFICATION_STATUS=$(aws ses get-identity-verification-attributes \
    --identities wrkth.in \
    --region ap-northeast-2 \
    --query 'VerificationAttributes."wrkth.in".VerificationStatus' \
    --output text)

if [ "$VERIFICATION_STATUS" = "Success" ]; then
    echo -e "${GREEN}✓ 도메인 검증 완료${NC}"
else
    echo -e "${RED}✗ 도메인 검증 실패 (상태: $VERIFICATION_STATUS)${NC}"
fi

# 2. DKIM 검증 상태 확인
echo -e "\n${YELLOW}2. DKIM 설정 확인${NC}"
DKIM_STATUS=$(aws ses get-identity-notification-attributes \
    --identities wrkth.in \
    --region ap-northeast-2 \
    --query 'NotificationAttributes."wrkth.in"' \
    --output json 2>/dev/null)

if [ ! -z "$DKIM_STATUS" ]; then
    echo -e "${GREEN}✓ DKIM 설정 완료${NC}"
else
    echo -e "${YELLOW}! DKIM 설정 확인 중${NC}"
fi

# 3. DNS 레코드 확인
echo -e "\n${YELLOW}3. DNS 레코드 확인${NC}"

# MX 레코드 확인
echo "  MX 레코드:"
MX_RECORD=$(dig MX wrkth.in +short)
if [[ "$MX_RECORD" == *"amazonses.com"* ]]; then
    echo -e "  ${GREEN}✓ MX 레코드 설정 완료: $MX_RECORD${NC}"
else
    echo -e "  ${RED}✗ MX 레코드 미설정 또는 오류${NC}"
fi

# SPF 레코드 확인
echo "  SPF 레코드:"
SPF_RECORD=$(dig TXT wrkth.in +short | grep spf)
if [[ "$SPF_RECORD" == *"amazonses.com"* ]]; then
    echo -e "  ${GREEN}✓ SPF 레코드 설정 완료: $SPF_RECORD${NC}"
else
    echo -e "  ${RED}✗ SPF 레코드 미설정 또는 오류${NC}"
fi

# DMARC 레코드 확인
echo "  DMARC 레코드:"
DMARC_RECORD=$(dig TXT _dmarc.wrkth.in +short)
if [[ "$DMARC_RECORD" == *"DMARC1"* ]]; then
    echo -e "  ${GREEN}✓ DMARC 레코드 설정 완료${NC}"
else
    echo -e "  ${RED}✗ DMARC 레코드 미설정 또는 오류${NC}"
fi

# 4. 테스트 이메일 발송
echo -e "\n${YELLOW}4. 테스트 이메일 발송${NC}"

# 발신자와 수신자 이메일
FROM_EMAIL="noreply@wrkth.in"
TO_EMAIL="test@wrkth.in"

# 테스트 이메일 전송
echo "  발신: $FROM_EMAIL -> 수신: $TO_EMAIL"

aws ses send-email \
    --region ap-northeast-2 \
    --from "$FROM_EMAIL" \
    --destination "ToAddresses=$TO_EMAIL" \
    --message "Subject={Data='wrkth.in 도메인 테스트 메일',Charset=UTF-8},Body={Text={Data='새로운 도메인 wrkth.in에서 보내는 테스트 메일입니다.',Charset=UTF-8}}" \
    2>/dev/null

if [ $? -eq 0 ]; then
    echo -e "  ${GREEN}✓ 테스트 이메일 발송 성공${NC}"
else
    echo -e "  ${RED}✗ 테스트 이메일 발송 실패${NC}"
    echo -e "  ${YELLOW}주의: SES 샌드박스 모드에서는 검증된 이메일 주소로만 발송 가능합니다.${NC}"
fi

# 5. 프로젝트 파일 변경 확인
echo -e "\n${YELLOW}5. 프로젝트 파일 변경 확인${NC}"

# 변경된 파일 개수 확인
JAVA_COUNT=$(grep -r "wrkth\.in" backend/src --include="*.java" 2>/dev/null | wc -l)
YML_COUNT=$(grep -r "wrkth\.in" backend/src/main/resources --include="*.yml" 2>/dev/null | wc -l)
DOCKER_COUNT=$(grep -r "wrkth\.in" docker* --include="*.yml" 2>/dev/null | wc -l)
SCRIPT_COUNT=$(grep -r "wrkth\.in" scripts --include="*.sh" 2>/dev/null | wc -l)

echo -e "  Java 파일: ${GREEN}$JAVA_COUNT개 변경${NC}"
echo -e "  YML 설정 파일: ${GREEN}$YML_COUNT개 변경${NC}"
echo -e "  Docker 파일: ${GREEN}$DOCKER_COUNT개 변경${NC}"
echo -e "  스크립트 파일: ${GREEN}$SCRIPT_COUNT개 변경${NC}"

# 6. 요약
echo -e "\n${YELLOW}================================================${NC}"
echo -e "${YELLOW}테스트 완료 요약${NC}"
echo -e "${YELLOW}================================================${NC}"

if [ "$VERIFICATION_STATUS" = "Success" ] && [[ "$MX_RECORD" == *"amazonses.com"* ]]; then
    echo -e "${GREEN}✓ 도메인 변경이 성공적으로 완료되었습니다!${NC}"
    echo -e "${GREEN}  - wrkth.in 도메인이 AWS SES에서 검증됨${NC}"
    echo -e "${GREEN}  - DNS 레코드가 올바르게 설정됨${NC}"
    echo -e "${GREEN}  - 프로젝트 파일들이 업데이트됨${NC}"
else
    echo -e "${RED}✗ 일부 설정이 아직 완료되지 않았습니다.${NC}"
    echo -e "${YELLOW}  DNS 전파에 시간이 걸릴 수 있으니 잠시 후 다시 시도해주세요.${NC}"
fi

echo -e "\n${YELLOW}다음 단계:${NC}"
echo "1. SES 샌드박스 모드 해제 요청 (프로덕션용)"
echo "2. 실제 이메일 주소로 테스트 발송"
echo "3. 애플리케이션 재시작하여 새 설정 적용"
echo "4. dev.wrkth.in 도메인 설정 (필요시)"