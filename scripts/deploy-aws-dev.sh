#!/bin/bash

# AWS 개발 서버 Docker 기반 배포 스크립트 (개선 버전)
# 로컬에서 빌드한 이미지를 ECR에서 가져와서 배포
# wrkth.in 도메인용

set -e

# 색상 정의
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# 설정
PROJECT_NAME="workith-mail"
EC2_HOST="43.200.102.221"
EC2_USER="ec2-user"
KEY_PATH="${HOME}/.ssh/workith-mail-dev.pem"
REMOTE_DIR="/home/ec2-user/${PROJECT_NAME}"
ENV_FILE=".env.aws-dev"
COMPOSE_FILE="docker-compose.aws-dev.yml"
AWS_REGION="ap-northeast-2"
AWS_ACCOUNT_ID="935827529759"
ECR_REGISTRY="${AWS_ACCOUNT_ID}.dkr.ecr.${AWS_REGION}.amazonaws.com"

echo -e "${BLUE}================================================${NC}"
echo -e "${BLUE}  AWS 개발 서버 Docker 배포 스크립트 (개선 버전)${NC}"
echo -e "${BLUE}  도메인: wrkth.in${NC}"
echo -e "${BLUE}  ECR 레지스트리: ${ECR_REGISTRY}${NC}"
echo -e "${BLUE}================================================${NC}"

# 0. 로컬 이미지 빌드 및 ECR 푸시 확인
echo -e "\n${YELLOW}0. ECR 이미지 확인${NC}"
echo "최신 이미지가 ECR에 푸시되었는지 확인하세요."
echo "푸시하지 않았다면 먼저 아래 명령을 실행하세요:"
echo -e "${BLUE}  ./scripts/build-and-push-ecr.sh${NC}"
echo ""
read -p "ECR에 최신 이미지가 푸시되었습니까? (y/N) " -n 1 -r
echo
if [[ ! $REPLY =~ ^[Yy]$ ]]; then
    echo -e "${YELLOW}먼저 build-and-push-ecr.sh를 실행하세요.${NC}"
    exit 1
fi

# 1. 사전 확인
echo -e "\n${YELLOW}1. 사전 확인${NC}"

# SSH 키 확인
if [ ! -f "${KEY_PATH}" ]; then
    echo -e "${RED}✗ SSH 키를 찾을 수 없습니다: ${KEY_PATH}${NC}"
    exit 1
fi
echo -e "${GREEN}✓ SSH 키 확인 완료${NC}"

# 환경변수 파일 확인
if [ ! -f "${ENV_FILE}" ]; then
    echo -e "${RED}✗ 환경변수 파일을 찾을 수 없습니다: ${ENV_FILE}${NC}"
    exit 1
fi
echo -e "${GREEN}✓ 환경변수 파일 확인 완료${NC}"

# Docker Compose 파일 확인
if [ ! -f "${COMPOSE_FILE}" ]; then
    echo -e "${RED}✗ Docker Compose 파일을 찾을 수 없습니다: ${COMPOSE_FILE}${NC}"
    exit 1
fi
echo -e "${GREEN}✓ Docker Compose 파일 확인 완료${NC}"

# 2. EC2 연결 테스트
echo -e "\n${YELLOW}2. EC2 인스턴스 연결 테스트${NC}"
ssh -i "${KEY_PATH}" -o ConnectTimeout=5 "${EC2_USER}@${EC2_HOST}" "echo '연결 성공'" > /dev/null 2>&1
if [ $? -eq 0 ]; then
    echo -e "${GREEN}✓ EC2 인스턴스 연결 성공${NC}"
else
    echo -e "${RED}✗ EC2 인스턴스 연결 실패${NC}"
    exit 1
fi

# 3. 원격 디렉토리 준비 (최소화)
echo -e "\n${YELLOW}3. 원격 디렉토리 준비${NC}"
ssh -i "${KEY_PATH}" "${EC2_USER}@${EC2_HOST}" << EOF
    mkdir -p ${REMOTE_DIR}/{config/nginx/conf.d,volumes}
    mkdir -p ${REMOTE_DIR}/volumes/{postgres_data,redis_data,minio_data,mail_data,nginx_logs,app_logs,quarantine,filter_logs,postfix_spool}
EOF
echo -e "${GREEN}✓ 디렉토리 구조 생성 완료${NC}"

# 4. 설정 파일만 전송 (Docker 빌드 파일 제외)
echo -e "\n${YELLOW}4. 설정 파일 전송${NC}"

# Docker Compose 파일 전송
echo "  - Docker Compose 파일 전송 중..."
scp -i "${KEY_PATH}" "${COMPOSE_FILE}" "${EC2_USER}@${EC2_HOST}:${REMOTE_DIR}/"

# 환경변수 파일 전송
echo "  - 환경변수 파일 전송 중..."
scp -i "${KEY_PATH}" "${ENV_FILE}" "${EC2_USER}@${EC2_HOST}:${REMOTE_DIR}/.env"

# Nginx 설정 파일 전송
echo "  - Nginx 설정 파일 전송 중..."
if [ -d "config/nginx" ]; then
    scp -i "${KEY_PATH}" -r config/nginx/* "${EC2_USER}@${EC2_HOST}:${REMOTE_DIR}/config/nginx/"
fi

# 설정 파일만 전송 (빌드 파일 제외)
echo "  - 기타 설정 파일 전송 중..."
for dir in config/postfix config/dovecot config/mail-filter; do
    if [ -d "$dir" ]; then
        mkdir_path=$(dirname "${REMOTE_DIR}/${dir}")
        ssh -i "${KEY_PATH}" "${EC2_USER}@${EC2_HOST}" "mkdir -p ${mkdir_path}"
        scp -i "${KEY_PATH}" -r "$dir" "${EC2_USER}@${EC2_HOST}:${mkdir_path}/" 2>/dev/null || true
    fi
done

echo -e "${GREEN}✓ 파일 전송 완료${NC}"

# 5. 기존 컨테이너 정리 (옵션)
echo -e "\n${YELLOW}5. 기존 컨테이너 정리${NC}"
read -p "기존 컨테이너를 중지하고 삭제하시겠습니까? (y/N) " -n 1 -r
echo
if [[ $REPLY =~ ^[Yy]$ ]]; then
    ssh -i "${KEY_PATH}" "${EC2_USER}@${EC2_HOST}" << EOF
        cd ${REMOTE_DIR}
        # 호스트 Nginx 중지 (있는 경우)
        sudo systemctl stop nginx 2>/dev/null || true
        
        # Docker 컨테이너 정리
        docker-compose -f ${COMPOSE_FILE} down 2>/dev/null || true
        
        # 기존 Docker Nginx 제거 (포트 충돌 방지)
        docker stop workith-mail-nginx 2>/dev/null || true
        docker rm workith-mail-nginx 2>/dev/null || true
        
        # 오래된 이미지 정리 (선택적)
        docker image prune -f 2>/dev/null || true
EOF
    echo -e "${GREEN}✓ 기존 컨테이너 정리 완료${NC}"
fi

# 6. ECR 로그인 및 이미지 가져오기
echo -e "\n${YELLOW}6. ECR 로그인 및 이미지 가져오기${NC}"
ssh -i "${KEY_PATH}" "${EC2_USER}@${EC2_HOST}" << EOF
    # ECR 로그인
    aws ecr get-login-password --region ${AWS_REGION} | \
    docker login --username AWS --password-stdin ${ECR_REGISTRY}
    
    cd ${REMOTE_DIR}
    
    # 환경변수 로드
    export \$(cat .env | grep -v '^#' | xargs)
    
    # 최신 이미지 가져오기 (pull)
    echo "ECR에서 최신 이미지를 가져오는 중..."
    
    # Frontend 이미지
    docker pull ${ECR_REGISTRY}/${PROJECT_NAME}-frontend:latest
    
    # Backend 이미지
    docker pull ${ECR_REGISTRY}/${PROJECT_NAME}-backend:latest
    
    # Postfix 이미지
    docker pull ${ECR_REGISTRY}/${PROJECT_NAME}-postfix:latest
    
    # Dovecot 이미지
    docker pull ${ECR_REGISTRY}/${PROJECT_NAME}-dovecot:latest
    
    # Mail Filter 이미지
    docker pull ${ECR_REGISTRY}/${PROJECT_NAME}-mail-filter:latest
EOF
echo -e "${GREEN}✓ ECR 이미지 가져오기 완료${NC}"

# 7. Docker 컨테이너 시작 (빌드 없이)
echo -e "\n${YELLOW}7. Docker 컨테이너 시작${NC}"
ssh -i "${KEY_PATH}" "${EC2_USER}@${EC2_HOST}" << EOF
    cd ${REMOTE_DIR}
    
    # 환경변수 로드
    export \$(cat .env | grep -v '^#' | xargs)
    
    # Docker Compose 실행 (빌드 없이)
    docker-compose -f ${COMPOSE_FILE} up -d
    
    # 상태 확인
    sleep 10
    docker-compose -f ${COMPOSE_FILE} ps
EOF

# 8. 헬스체크
echo -e "\n${YELLOW}8. 서비스 헬스체크${NC}"

# Frontend 확인
echo -n "  - Frontend 상태 확인..."
FRONTEND_STATUS=$(ssh -i "${KEY_PATH}" "${EC2_USER}@${EC2_HOST}" "docker ps --filter name=${PROJECT_NAME}-frontend --format '{{.Status}}'" 2>/dev/null)
if [[ $FRONTEND_STATUS == *"Up"* ]]; then
    echo -e " ${GREEN}✓ 정상${NC}"
else
    echo -e " ${RED}✗ 실패${NC}"
fi

# Nginx 확인
echo -n "  - Nginx 상태 확인..."
NGINX_STATUS=$(ssh -i "${KEY_PATH}" "${EC2_USER}@${EC2_HOST}" "docker ps --filter name=${PROJECT_NAME}-nginx --format '{{.Status}}'" 2>/dev/null)
if [[ $NGINX_STATUS == *"Up"* ]]; then
    echo -e " ${GREEN}✓ 정상${NC}"
else
    echo -e " ${RED}✗ 실패${NC}"
fi

# Backend 확인
echo -n "  - Backend 상태 확인..."
sleep 5
BACKEND_HEALTH=$(curl -s -o /dev/null -w "%{http_code}" https://dev.wrkth.in/actuator/health 2>/dev/null || echo "000")
if [ "$BACKEND_HEALTH" == "200" ]; then
    echo -e " ${GREEN}✓ 정상${NC}"
else
    echo -e " ${YELLOW}! 시작 중... (HTTP: $BACKEND_HEALTH)${NC}"
fi

# PostgreSQL 확인
echo -n "  - PostgreSQL 상태 확인..."
PG_STATUS=$(ssh -i "${KEY_PATH}" "${EC2_USER}@${EC2_HOST}" "docker ps --filter name=${PROJECT_NAME}-postgres --format '{{.Status}}'" 2>/dev/null)
if [[ $PG_STATUS == *"Up"* ]]; then
    echo -e " ${GREEN}✓ 정상${NC}"
else
    echo -e " ${RED}✗ 실패${NC}"
fi

# Redis 확인
echo -n "  - Redis 상태 확인..."
REDIS_STATUS=$(ssh -i "${KEY_PATH}" "${EC2_USER}@${EC2_HOST}" "docker ps --filter name=${PROJECT_NAME}-redis --format '{{.Status}}'" 2>/dev/null)
if [[ $REDIS_STATUS == *"Up"* ]]; then
    echo -e " ${GREEN}✓ 정상${NC}"
else
    echo -e " ${RED}✗ 실패${NC}"
fi

# Postfix 확인
echo -n "  - Postfix 상태 확인..."
POSTFIX_STATUS=$(ssh -i "${KEY_PATH}" "${EC2_USER}@${EC2_HOST}" "docker ps --filter name=${PROJECT_NAME}-postfix --format '{{.Status}}'" 2>/dev/null)
if [[ $POSTFIX_STATUS == *"Up"* ]]; then
    echo -e " ${GREEN}✓ 정상${NC}"
else
    echo -e " ${RED}✗ 실패${NC}"
fi

# Dovecot 확인
echo -n "  - Dovecot 상태 확인..."
DOVECOT_STATUS=$(ssh -i "${KEY_PATH}" "${EC2_USER}@${EC2_HOST}" "docker ps --filter name=${PROJECT_NAME}-dovecot --format '{{.Status}}'" 2>/dev/null)
if [[ $DOVECOT_STATUS == *"Up"* ]]; then
    echo -e " ${GREEN}✓ 정상${NC}"
else
    echo -e " ${RED}✗ 실패${NC}"
fi

# 9. SSL 인증서 확인
echo -e "\n${YELLOW}9. SSL 인증서 확인${NC}"
SSL_CHECK=$(curl -I https://dev.wrkth.in 2>&1 | grep "HTTP/2" || echo "")
if [ ! -z "$SSL_CHECK" ]; then
    echo -e "${GREEN}✓ HTTPS 연결 정상${NC}"
else
    echo -e "${YELLOW}! HTTPS 연결 확인 필요${NC}"
fi

# 10. 컨테이너 리소스 사용량 확인
echo -e "\n${YELLOW}10. 컨테이너 리소스 사용량${NC}"
ssh -i "${KEY_PATH}" "${EC2_USER}@${EC2_HOST}" << EOF
    docker stats --no-stream --format "table {{.Name}}\t{{.CPUPerc}}\t{{.MemUsage}}\t{{.MemPerc}}"
EOF

# 11. 완료 메시지
echo -e "\n${BLUE}================================================${NC}"
echo -e "${GREEN}배포가 완료되었습니다!${NC}"
echo -e "${BLUE}================================================${NC}"
echo
echo "접속 URL:"
echo "  - 애플리케이션: https://dev.wrkth.in"
echo "  - Swagger UI: https://dev.wrkth.in/swagger-ui.html"
echo "  - MailHog: https://mail.wrkth.in"
echo "  - MinIO Console: http://${EC2_HOST}:9001"
echo
echo "로그 확인:"
echo "  ssh -i ${KEY_PATH} ${EC2_USER}@${EC2_HOST}"
echo "  cd ${REMOTE_DIR}"
echo "  docker-compose -f ${COMPOSE_FILE} logs -f [서비스명]"
echo
echo "이미지 업데이트 절차:"
echo "  1. 로컬에서 코드 수정"
echo "  2. ./scripts/build-and-push-ecr.sh 실행 (로컬 빌드 및 ECR 푸시)"
echo "  3. ./scripts/deploy-aws-dev.sh 실행 (ECR에서 가져와서 배포)"
echo
echo "Frontend URL: http://${EC2_HOST}:3000"
echo
echo -e "${YELLOW}주의: 백엔드가 완전히 시작되는데 1-2분이 소요될 수 있습니다.${NC}"