#!/bin/bash

# ECR 레포지토리 상태 및 이미지 푸시 시간 확인 스크립트

set -e

# 색상 정의
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
CYAN='\033[0;36m'
MAGENTA='\033[0;35m'
NC='\033[0m' # No Color

# 설정
PROJECT_NAME="workith-mail"
AWS_REGION="ap-northeast-2"
AWS_ACCOUNT_ID="935827529759"
ECR_REGISTRY="${AWS_ACCOUNT_ID}.dkr.ecr.${AWS_REGION}.amazonaws.com"

# 레포지토리 목록
REPOSITORIES=(
    "${PROJECT_NAME}-backend"
    "${PROJECT_NAME}-frontend"
    "${PROJECT_NAME}-postfix"
    "${PROJECT_NAME}-dovecot"
    "${PROJECT_NAME}-mail-filter"
)

echo -e "${BLUE}================================================${NC}"
echo -e "${BLUE}  ECR 레포지토리 및 이미지 상태 확인${NC}"
echo -e "${BLUE}  $(date '+%Y-%m-%d %H:%M:%S')${NC}"
echo -e "${BLUE}================================================${NC}"

# 현재 시간 (epoch)
CURRENT_TIME=$(date +%s)

# 모든 ECR 레포지토리 목록 가져오기
echo -e "\n${YELLOW}ECR 레포지토리 상태:${NC}"
ALL_REPOS=$(aws ecr describe-repositories --region ${AWS_REGION} --query "repositories[].repositoryName" --output text 2>/dev/null || echo "")

if [ -z "$ALL_REPOS" ]; then
    echo -e "${RED}ECR 레포지토리를 가져올 수 없습니다.${NC}"
    echo "AWS CLI 설정을 확인하세요."
    exit 1
fi

echo -e "\n${CYAN}레포지토리별 이미지 정보:${NC}"
echo -e "${CYAN}━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━${NC}"

# 각 레포지토리 확인
for REPO_NAME in "${REPOSITORIES[@]}"; do
    echo -e "\n${MAGENTA}▸ ${REPO_NAME}${NC}"
    
    if echo "$ALL_REPOS" | grep -q "$REPO_NAME"; then
        # 레포지토리가 존재하면 이미지 정보 가져오기
        
        # 최신 이미지 정보 가져오기 (latest 태그)
        LATEST_IMAGE_INFO=$(aws ecr describe-images \
            --repository-name ${REPO_NAME} \
            --region ${AWS_REGION} \
            --query 'imageDetails[?imageTags[?contains(@, `latest`) == `true`]] | [0].[imagePushedAt, imageSizeInBytes, imageDigest]' \
            --output text 2>/dev/null || echo "")
        
        if [ ! -z "$LATEST_IMAGE_INFO" ]; then
            PUSHED_AT=$(echo "$LATEST_IMAGE_INFO" | awk '{print $1}')
            IMAGE_SIZE=$(echo "$LATEST_IMAGE_INFO" | awk '{print $2}')
            IMAGE_DIGEST=$(echo "$LATEST_IMAGE_INFO" | awk '{print $3}' | cut -d: -f2 | cut -c1-12)
            
            # 크기를 MB로 변환
            if [ ! -z "$IMAGE_SIZE" ]; then
                IMAGE_SIZE_MB=$(echo "scale=2; $IMAGE_SIZE / 1024 / 1024" | bc)
            else
                IMAGE_SIZE_MB="N/A"
            fi
            
            # 푸시된 시간 계산
            if [ ! -z "$PUSHED_AT" ]; then
                # ISO 8601 형식을 처리
                PUSHED_TIMESTAMP=$(date -j -f "%Y-%m-%dT%H:%M:%S" "${PUSHED_AT%%.*}" +%s 2>/dev/null || date -d "${PUSHED_AT}" +%s 2>/dev/null || echo "0")
                
                if [ "$PUSHED_TIMESTAMP" -ne "0" ]; then
                    TIME_DIFF=$((CURRENT_TIME - PUSHED_TIMESTAMP))
                    
                    # 시간 차이를 읽기 쉬운 형식으로 변환
                    if [ $TIME_DIFF -lt 60 ]; then
                        TIME_AGO="${TIME_DIFF}초 전"
                    elif [ $TIME_DIFF -lt 3600 ]; then
                        MINUTES=$((TIME_DIFF / 60))
                        TIME_AGO="${MINUTES}분 전"
                    elif [ $TIME_DIFF -lt 86400 ]; then
                        HOURS=$((TIME_DIFF / 3600))
                        TIME_AGO="${HOURS}시간 전"
                    else
                        DAYS=$((TIME_DIFF / 86400))
                        TIME_AGO="${DAYS}일 전"
                    fi
                    
                    # 로컬 시간으로 변환
                    LOCAL_TIME=$(date -j -f "%Y-%m-%dT%H:%M:%S" "${PUSHED_AT%%.*}" "+%Y-%m-%d %H:%M:%S" 2>/dev/null || date -d "${PUSHED_AT}" "+%Y-%m-%d %H:%M:%S" 2>/dev/null || echo "N/A")
                else
                    TIME_AGO="N/A"
                    LOCAL_TIME="N/A"
                fi
            else
                TIME_AGO="N/A"
                LOCAL_TIME="N/A"
            fi
            
            echo -e "  ${GREEN}✓${NC} 상태: ${GREEN}이미지 존재${NC}"
            echo -e "  📦 태그: latest"
            echo -e "  📅 푸시 시간: ${LOCAL_TIME} (${TIME_AGO})"
            echo -e "  💾 이미지 크기: ${IMAGE_SIZE_MB} MB"
            echo -e "  🔑 다이제스트: ${IMAGE_DIGEST}..."
            
            # 추가 태그 확인 (타임스탬프 태그)
            OTHER_TAGS=$(aws ecr describe-images \
                --repository-name ${REPO_NAME} \
                --region ${AWS_REGION} \
                --query 'imageDetails[?imageTags != `null`].imageTags[]' \
                --output text 2>/dev/null | grep -v "latest" | head -3 | tr '\n' ' ')
            
            if [ ! -z "$OTHER_TAGS" ]; then
                echo -e "  🏷️  기타 태그: ${OTHER_TAGS}"
            fi
            
        else
            echo -e "  ${YELLOW}⚠${NC} 상태: ${YELLOW}레포지토리는 존재하나 이미지 없음${NC}"
            echo -e "  💡 이미지를 푸시하려면: ./scripts/build-and-push-ecr.sh"
        fi
        
    else
        echo -e "  ${RED}✗${NC} 상태: ${RED}레포지토리 없음${NC}"
        echo -e "  💡 생성 명령: aws ecr create-repository --repository-name ${REPO_NAME} --region ${AWS_REGION}"
    fi
done

# 전체 요약
echo -e "\n${CYAN}━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━${NC}"
echo -e "\n${YELLOW}요약:${NC}"

# 각 레포지토리의 상태를 간단히 요약
READY_COUNT=0
MISSING_IMAGE_COUNT=0
MISSING_REPO_COUNT=0

for REPO_NAME in "${REPOSITORIES[@]}"; do
    if echo "$ALL_REPOS" | grep -q "$REPO_NAME"; then
        # 이미지 존재 여부 확인
        HAS_IMAGE=$(aws ecr describe-images \
            --repository-name ${REPO_NAME} \
            --region ${AWS_REGION} \
            --query 'imageDetails[?imageTags[?contains(@, `latest`) == `true`]] | length(@)' \
            --output text 2>/dev/null || echo "0")
        
        if [ "$HAS_IMAGE" -gt "0" ]; then
            ((READY_COUNT++))
        else
            ((MISSING_IMAGE_COUNT++))
        fi
    else
        ((MISSING_REPO_COUNT++))
    fi
done

TOTAL_COUNT=${#REPOSITORIES[@]}

echo -e "  • 준비 완료: ${GREEN}${READY_COUNT}/${TOTAL_COUNT}${NC}"
if [ $MISSING_IMAGE_COUNT -gt 0 ]; then
    echo -e "  • 이미지 없음: ${YELLOW}${MISSING_IMAGE_COUNT}${NC}"
fi
if [ $MISSING_REPO_COUNT -gt 0 ]; then
    echo -e "  • 레포지토리 없음: ${RED}${MISSING_REPO_COUNT}${NC}"
fi

# 모든 이미지가 준비되었는지 확인
if [ $READY_COUNT -eq $TOTAL_COUNT ]; then
    echo -e "\n${GREEN}✅ 모든 이미지가 ECR에 준비되었습니다!${NC}"
    echo -e "${GREEN}   배포 준비 완료: ./scripts/deploy-aws-dev.sh${NC}"
else
    echo -e "\n${YELLOW}⚠️  일부 이미지가 누락되었습니다.${NC}"
    echo -e "${YELLOW}   이미지 빌드 및 푸시: ./scripts/build-and-push-ecr.sh${NC}"
fi

echo -e "\n${BLUE}================================================${NC}"
echo -e "${BLUE}  ECR 확인 완료${NC}"
echo -e "${BLUE}================================================${NC}"