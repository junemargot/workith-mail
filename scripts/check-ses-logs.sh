#!/bin/bash

# AWS SES 메일 로그 확인 스크립트
# 사용법: ./check-ses-logs.sh [시간(분)]

set -e

# 색상 정의
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

# 시간 파라미터 (기본 60분)
MINUTES=${1:-60}

echo -e "${GREEN}=== AWS SES 메일 확인 도구 ===${NC}"
echo ""

# 1. 발송 통계
echo -e "${YELLOW}1. 최근 ${MINUTES}분 발송 통계${NC}"
aws ses get-send-statistics --region ap-northeast-2 | jq '.SendDataPoints | sort_by(.Timestamp) | reverse | .[0:5]'
echo ""

# 2. 현재 할당량
echo -e "${YELLOW}2. 발송 할당량 상태${NC}"
aws ses get-send-quota --region ap-northeast-2 | jq '.'
echo ""

# 3. 검증된 이메일 목록
echo -e "${YELLOW}3. 검증된 이메일 주소${NC}"
aws ses list-identities --region ap-northeast-2 | jq '.Identities[]' -r | while read email; do
    STATUS=$(aws ses get-identity-verification-attributes \
        --identities "$email" \
        --region ap-northeast-2 \
        --query "VerificationAttributes.\"$email\".VerificationStatus" \
        --output text)
    
    if [ "$STATUS" == "Success" ]; then
        echo -e "${GREEN}✓${NC} $email"
    else
        echo -e "${RED}✗${NC} $email (상태: $STATUS)"
    fi
done
echo ""

# 4. Configuration Set 이벤트 (있는 경우)
echo -e "${YELLOW}4. Configuration Set 확인${NC}"
aws ses list-configuration-sets --region ap-northeast-2 2>/dev/null | jq '.ConfigurationSets[].Name' -r || echo "설정된 Configuration Set 없음"
echo ""

# 5. 이메일 메시지 ID 추적 (CloudWatch Logs)
echo -e "${YELLOW}5. CloudWatch 로그 그룹 확인${NC}"
aws logs describe-log-groups --region ap-northeast-2 2>/dev/null | jq '.logGroups[] | select(.logGroupName | contains("ses")) | .logGroupName' -r || echo "SES 관련 로그 그룹 없음"
echo ""

# 6. Gmail 확인 안내
echo -e "${BLUE}=== Gmail에서 확인하기 ===${NC}"
echo "1. Gmail 열기: https://mail.google.com"
echo "2. 다음 위치 확인:"
echo "   - 받은편지함 (Primary)"
echo "   - 프로모션 탭"
echo "   - 스팸함 (중요!)"
echo "   - 전체보관함"
echo ""
echo "3. 검색어 사용:"
echo "   - from:joonsung.um@gmail.com"
echo "   - subject:\"AWS SES\""
echo "   - subject:\"테스트\""
echo "   - after:$(date +%Y/%m/%d)"
echo ""

# 7. 메일 도착 확인
echo -e "${GREEN}=== 메일 도착 체크리스트 ===${NC}"
echo "□ Gmail 받은편지함 확인"
echo "□ Gmail 스팸함 확인"
echo "□ Gmail 프로모션 탭 확인"
echo "□ Workith Mail 보낸메일함 확인 (완료 ✓)"
echo "□ AWS SES 통계 확인 (완료 ✓)"
echo ""

# 8. 문제 해결
echo -e "${RED}=== 메일이 안 보인다면? ===${NC}"
echo "1. 스팸함 반드시 확인"
echo "2. Gmail 필터 설정 확인"
echo "3. 검증된 이메일인지 확인"
echo "4. SES Sandbox 모드 제한 확인"
echo "5. Bounce/Complaint 발생 여부 확인"