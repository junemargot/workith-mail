#!/bin/bash

# AWS SES 이메일 발송 문제 해결 및 테스트 스크립트

set -e

# 색상 정의
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

echo -e "${GREEN}=== Workith Mail AWS SES 설정 및 테스트 ===${NC}"
echo ""

# 1. Docker 컨테이너 확인 및 시작
echo -e "${YELLOW}1. Docker 컨테이너 상태 확인${NC}"
if docker ps | grep -q workith-mail-postgres; then
    echo -e "${GREEN}✓ PostgreSQL 컨테이너 실행 중${NC}"
else
    echo -e "${RED}PostgreSQL 컨테이너가 실행되지 않음. 시작 중...${NC}"
    docker-compose up -d postgres redis minio mailhog
    sleep 5
fi

# 2. 데이터베이스 연결 테스트
echo -e "${YELLOW}2. 데이터베이스 연결 테스트${NC}"
if docker exec workith-mail-postgres psql -U mail_user -d mail_db -c "SELECT 1" > /dev/null 2>&1; then
    echo -e "${GREEN}✓ 데이터베이스 연결 성공${NC}"
else
    echo -e "${RED}✗ 데이터베이스 연결 실패${NC}"
    echo "Docker 컨테이너를 재시작해주세요: docker-compose down && docker-compose up -d"
    exit 1
fi

# 3. AWS 자격 증명 확인
echo -e "${YELLOW}3. AWS 자격 증명 확인${NC}"
if aws sts get-caller-identity > /dev/null 2>&1; then
    echo -e "${GREEN}✓ AWS 자격 증명 설정됨${NC}"
    aws sts get-caller-identity | jq '.Account, .UserId'
else
    echo -e "${RED}✗ AWS 자격 증명이 없습니다${NC}"
    echo "AWS 자격 증명을 설정해주세요: aws configure"
    exit 1
fi

# 4. 백엔드 시작
echo -e "${YELLOW}4. 백엔드 애플리케이션 시작${NC}"
echo "백엔드를 시작합니다 (포트 8082)..."

# 기존 프로세스 종료
if lsof -i :8082 > /dev/null 2>&1; then
    echo "기존 백엔드 프로세스 종료 중..."
    kill -9 $(lsof -t -i:8082) 2>/dev/null || true
    sleep 2
fi

# 백엔드 시작 (백그라운드)
cd backend
./gradlew bootRun > ../logs/backend.log 2>&1 &
BACKEND_PID=$!
echo "백엔드 PID: $BACKEND_PID"

# 백엔드 시작 대기
echo "백엔드 시작 대기 중..."
for i in {1..30}; do
    if curl -s http://localhost:8082/actuator/health > /dev/null 2>&1; then
        echo -e "${GREEN}✓ 백엔드 시작 완료${NC}"
        break
    fi
    echo -n "."
    sleep 2
done

# 5. SES 초기화 확인
echo -e "${YELLOW}5. AWS SES 초기화 확인${NC}"
if grep -q "AWS SES EmailService 초기화 완료" logs/backend.log; then
    echo -e "${GREEN}✓ AWS SES 서비스 초기화 성공${NC}"
    grep "AWS SES" logs/backend.log | tail -5
else
    echo -e "${YELLOW}⚠ AWS SES 초기화 로그를 찾을 수 없음${NC}"
fi

# 6. 프론트엔드 시작
echo -e "${YELLOW}6. 프론트엔드 애플리케이션 시작${NC}"

# 기존 프로세스 종료
if lsof -i :3001 > /dev/null 2>&1; then
    echo "기존 프론트엔드 프로세스 종료 중..."
    kill -9 $(lsof -t -i:3001) 2>/dev/null || true
    sleep 2
fi

cd ../frontend
pnpm install
pnpm run dev > ../logs/frontend.log 2>&1 &
FRONTEND_PID=$!
echo "프론트엔드 PID: $FRONTEND_PID"

# 프론트엔드 시작 대기
echo "프론트엔드 시작 대기 중..."
for i in {1..20}; do
    if curl -s http://localhost:3001 > /dev/null 2>&1; then
        echo -e "${GREEN}✓ 프론트엔드 시작 완료${NC}"
        break
    fi
    echo -n "."
    sleep 2
done

# 7. 테스트 안내
echo ""
echo -e "${BLUE}=== 이메일 발송 테스트 방법 ===${NC}"
echo "1. 웹 브라우저 열기: http://localhost:3001"
echo "2. Mock 로그인 클릭"
echo "3. 메일 작성 버튼 클릭"
echo "4. 수신자에 검증된 이메일 입력:"
echo "   - joonsung.um@gmail.com"
echo "   - ujs84711@gmail.com"
echo "5. 제목과 내용 작성 후 발송"
echo ""
echo -e "${GREEN}=== Gmail에서 확인 ===${NC}"
echo "1. Gmail 열기: https://mail.google.com"
echo "2. 받은편지함 확인"
echo "3. 스팸함도 확인 (중요!)"
echo ""
echo -e "${YELLOW}=== 로그 확인 ===${NC}"
echo "백엔드 로그: tail -f logs/backend.log | grep -E 'SES|메일'"
echo "프론트엔드 로그: tail -f logs/frontend.log"
echo ""
echo -e "${GREEN}백엔드 PID: $BACKEND_PID${NC}"
echo -e "${GREEN}프론트엔드 PID: $FRONTEND_PID${NC}"
echo ""
echo "종료하려면: kill $BACKEND_PID $FRONTEND_PID"