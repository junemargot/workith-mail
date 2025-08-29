#!/bin/bash

# ECR 푸시용 로컬 Docker 이미지 빌드 스크립트
# 모든 이미지를 로컬에서 빌드하고 ECR에 푸시

set -e

# 색상 정의
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# 설정
PROJECT_NAME="workith-mail"
AWS_REGION="ap-northeast-2"
AWS_ACCOUNT_ID="935827529759"
ECR_REGISTRY="${AWS_ACCOUNT_ID}.dkr.ecr.${AWS_REGION}.amazonaws.com"

# 빌드할 이미지 목록 (name:path 형식)
IMAGES=(
    "frontend:./frontend"
    "backend:./backend"
    "postfix:./docker/postfix"
    "dovecot:./docker/dovecot"
    "mail-filter:./docker/mail-filter"
)

# 이미지 태그
TAG=${1:-latest}
TIMESTAMP=$(date +%Y%m%d%H%M%S)

echo -e "${BLUE}================================================${NC}"
echo -e "${BLUE}  ECR Docker 이미지 빌드 및 푸시 스크립트${NC}"
echo -e "${BLUE}  태그: ${TAG}${NC}"
echo -e "${BLUE}  타임스탬프: ${TIMESTAMP}${NC}"
echo -e "${BLUE}================================================${NC}"

# 1. ECR 로그인
echo -e "\n${YELLOW}1. ECR 로그인${NC}"
aws ecr get-login-password --region ${AWS_REGION} | docker login --username AWS --password-stdin ${ECR_REGISTRY}
if [ $? -eq 0 ]; then
    echo -e "${GREEN}✓ ECR 로그인 성공${NC}"
else
    echo -e "${RED}✗ ECR 로그인 실패${NC}"
    exit 1
fi

# 2. ECR 레포지토리 확인 및 생성
echo -e "\n${YELLOW}2. ECR 레포지토리 확인${NC}"
for IMAGE_PAIR in "${IMAGES[@]}"; do
    IMAGE_NAME="${IMAGE_PAIR%%:*}"
    REPO_NAME="${PROJECT_NAME}-${IMAGE_NAME}"
    echo -n "  - ${REPO_NAME} 확인 중..."
    
    # 레포지토리 존재 확인
    aws ecr describe-repositories --repository-names ${REPO_NAME} --region ${AWS_REGION} > /dev/null 2>&1
    if [ $? -ne 0 ]; then
        # 레포지토리 생성
        aws ecr create-repository \
            --repository-name ${REPO_NAME} \
            --region ${AWS_REGION} \
            --image-scanning-configuration scanOnPush=true \
            --encryption-configuration encryptionType=AES256 > /dev/null 2>&1
        
        if [ $? -eq 0 ]; then
            echo -e " ${GREEN}✓ 생성됨${NC}"
        else
            echo -e " ${RED}✗ 생성 실패${NC}"
            exit 1
        fi
    else
        echo -e " ${GREEN}✓ 존재함${NC}"
    fi
done

# 3. 백엔드 JAR 빌드 (Spring Boot)
echo -e "\n${YELLOW}3. Spring Boot JAR 빌드${NC}"
if [ -d "./backend" ]; then
    echo "  - Gradle 빌드 실행 중..."
    cd backend
    ./gradlew clean build -x test
    if [ $? -eq 0 ]; then
        echo -e "${GREEN}✓ JAR 빌드 성공${NC}"
    else
        echo -e "${RED}✗ JAR 빌드 실패${NC}"
        exit 1
    fi
    cd ..
fi

# 4. Docker 이미지 빌드 및 푸시
echo -e "\n${YELLOW}4. Docker 이미지 빌드 및 푸시${NC}"

for IMAGE_PAIR in "${IMAGES[@]}"; do
    IMAGE_NAME="${IMAGE_PAIR%%:*}"
    BUILD_PATH="${IMAGE_PAIR##*:}"
    REPO_NAME="${PROJECT_NAME}-${IMAGE_NAME}"
    FULL_IMAGE_NAME="${ECR_REGISTRY}/${REPO_NAME}"
    
    echo -e "\n  ${BLUE}[${IMAGE_NAME}]${NC}"
    
    # Dockerfile 경로 결정
    if [ "${IMAGE_NAME}" == "frontend" ]; then
        DOCKERFILE_PATH="${BUILD_PATH}/Dockerfile"
    elif [ "${IMAGE_NAME}" == "backend" ]; then
        DOCKERFILE_PATH="${BUILD_PATH}/Dockerfile"
    elif [ "${IMAGE_NAME}" == "postfix" ]; then
        DOCKERFILE_PATH="${BUILD_PATH}/Dockerfile.aws"
    elif [ "${IMAGE_NAME}" == "dovecot" ]; then
        DOCKERFILE_PATH="${BUILD_PATH}/Dockerfile.aws"
    elif [ "${IMAGE_NAME}" == "mail-filter" ]; then
        DOCKERFILE_PATH="${BUILD_PATH}/Dockerfile"
    fi
    
    # 빌드 컨텍스트 결정
    if [ "${IMAGE_NAME}" == "frontend" ]; then
        BUILD_CONTEXT="./frontend"
    elif [ "${IMAGE_NAME}" == "backend" ]; then
        BUILD_CONTEXT="./backend"
    else
        BUILD_CONTEXT="."
    fi
    
    # 이미지 빌드
    echo "    - 빌드 중..."
    docker build \
        -t ${FULL_IMAGE_NAME}:${TAG} \
        -t ${FULL_IMAGE_NAME}:${TIMESTAMP} \
        -f ${DOCKERFILE_PATH} \
        ${BUILD_CONTEXT}
    
    if [ $? -eq 0 ]; then
        echo -e "    ${GREEN}✓ 빌드 성공${NC}"
    else
        echo -e "    ${RED}✗ 빌드 실패${NC}"
        exit 1
    fi
    
    # 이미지 푸시
    echo "    - ECR로 푸시 중..."
    
    # latest 태그 푸시
    docker push ${FULL_IMAGE_NAME}:${TAG}
    if [ $? -eq 0 ]; then
        echo -e "    ${GREEN}✓ ${TAG} 태그 푸시 성공${NC}"
    else
        echo -e "    ${RED}✗ ${TAG} 태그 푸시 실패${NC}"
        exit 1
    fi
    
    # 타임스탬프 태그 푸시
    docker push ${FULL_IMAGE_NAME}:${TIMESTAMP}
    if [ $? -eq 0 ]; then
        echo -e "    ${GREEN}✓ ${TIMESTAMP} 태그 푸시 성공${NC}"
    else
        echo -e "    ${RED}✗ ${TIMESTAMP} 태그 푸시 실패${NC}"
        exit 1
    fi
done

# 5. 푸시된 이미지 확인
echo -e "\n${YELLOW}5. 푸시된 이미지 확인${NC}"
for IMAGE_PAIR in "${IMAGES[@]}"; do
    IMAGE_NAME="${IMAGE_PAIR%%:*}"
    REPO_NAME="${PROJECT_NAME}-${IMAGE_NAME}"
    echo -e "\n  ${BLUE}[${REPO_NAME}]${NC}"
    aws ecr list-images \
        --repository-name ${REPO_NAME} \
        --region ${AWS_REGION} \
        --query 'imageIds[?imageTag==`'"${TAG}"'` || imageTag==`'"${TIMESTAMP}"'`]' \
        --output table
done

# 6. 로컬 디스크 공간 정리 (선택적)
echo -e "\n${YELLOW}6. 로컬 이미지 정리${NC}"
read -p "로컬 Docker 이미지를 삭제하시겠습니까? (y/N) " -n 1 -r
echo
if [[ $REPLY =~ ^[Yy]$ ]]; then
    for IMAGE_PAIR in "${IMAGES[@]}"; do
        IMAGE_NAME="${IMAGE_PAIR%%:*}"
        REPO_NAME="${PROJECT_NAME}-${IMAGE_NAME}"
        FULL_IMAGE_NAME="${ECR_REGISTRY}/${REPO_NAME}"
        docker rmi ${FULL_IMAGE_NAME}:${TAG} 2>/dev/null || true
        docker rmi ${FULL_IMAGE_NAME}:${TIMESTAMP} 2>/dev/null || true
    done
    echo -e "${GREEN}✓ 로컬 이미지 정리 완료${NC}"
fi

# 7. 다음 단계 안내
echo -e "\n${BLUE}================================================${NC}"
echo -e "${GREEN}이미지 빌드 및 푸시가 완료되었습니다!${NC}"
echo -e "${BLUE}================================================${NC}"
echo
echo "푸시된 이미지:"
for IMAGE_PAIR in "${IMAGES[@]}"; do
    IMAGE_NAME="${IMAGE_PAIR%%:*}"
    REPO_NAME="${PROJECT_NAME}-${IMAGE_NAME}"
    echo "  - ${ECR_REGISTRY}/${REPO_NAME}:${TAG}"
    echo "  - ${ECR_REGISTRY}/${REPO_NAME}:${TIMESTAMP}"
done
echo
echo "다음 단계:"
echo "  1. docker-compose.aws-dev.yml 파일에서 이미지 참조 업데이트"
echo "  2. deploy-aws-dev.sh 스크립트 실행하여 배포"
echo
echo "배포 명령:"
echo "  ./scripts/deploy-aws-dev.sh"