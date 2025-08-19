#!/bin/bash

# 빠른 AWS SES 테스트 스크립트
# 즉시 실행 가능한 테스트 명령어 모음

set -e

echo "=== AWS SES 빠른 테스트 가이드 ==="
echo ""

# 1. 이메일 검증
echo "1️⃣ 이메일 주소 검증 (먼저 실행)"
echo "----------------------------------------"
echo "aws ses verify-email-identity --email-address joonsung.um@gmail.com --region ap-northeast-2"
echo ""
echo "검증 메일이 도착하면 링크를 클릭하세요."
echo ""

# 2. 검증 상태 확인
echo "2️⃣ 검증된 이메일 목록 확인"
echo "----------------------------------------"
echo "aws ses list-verified-email-addresses --region ap-northeast-2"
echo ""

# 3. CLI로 테스트 메일 발송
echo "3️⃣ AWS CLI로 직접 테스트 메일 발송"
echo "----------------------------------------"
cat << 'EOF'
aws ses send-email \
  --from dev@workith.com \
  --to joonsung.um@gmail.com \
  --subject "[테스트] AWS SES CLI 테스트" \
  --text "AWS CLI를 통한 SES 테스트 메일입니다." \
  --region ap-northeast-2
EOF
echo ""

# 4. API 테스트 (로그인 필요)
echo "4️⃣ 애플리케이션 API로 테스트"
echo "----------------------------------------"
echo "먼저 Google OAuth 로그인:"
echo "open https://dev.workith.com/oauth2/authorization/google"
echo ""
echo "JWT 토큰 획득 후:"
cat << 'EOF'
JWT_TOKEN="your-jwt-token-here"
curl -X POST https://dev.workith.com/api/v1/messages \
  -H "Authorization: Bearer $JWT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "to": ["joonsung.um@gmail.com"],
    "subject": "[테스트] API 메일 발송",
    "body": "Workith Mail API를 통한 테스트 메일입니다."
  }'
EOF
echo ""

# 5. 발송 통계 확인
echo "5️⃣ 발송 통계 및 할당량 확인"
echo "----------------------------------------"
echo "aws ses get-send-statistics --region ap-northeast-2"
echo "aws ses get-send-quota --region ap-northeast-2"
echo ""

# 6. CloudWatch 로그 확인
echo "6️⃣ 실시간 로그 모니터링"
echo "----------------------------------------"
echo "aws logs tail /aws/elasticbeanstalk/workith-mail-dev/var/log/eb-engine.log --follow --region ap-northeast-2"
echo ""

# 7. SSH로 서버 접속
echo "7️⃣ EC2 서버 직접 접속"
echo "----------------------------------------"
echo "ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@43.200.102.221"
echo ""
echo "또는"
echo "ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@dev.workith.com"
echo ""

# 8. Docker 컨테이너 로그 확인
echo "8️⃣ Docker 컨테이너 로그 확인 (SSH 접속 후)"
echo "----------------------------------------"
echo "docker-compose logs -f backend"
echo "docker-compose logs -f frontend"
echo ""

echo "=== 테스트 체크리스트 ==="
echo "✅ 이메일 주소 검증 완료"
echo "✅ AWS CLI 설치 및 설정 완료"
echo "✅ JWT 토큰 획득"
echo "✅ 검증된 수신 이메일 준비"
echo "✅ CloudWatch 권한 확인"
echo ""

echo "=== 주의사항 ==="
echo "⚠️  Sandbox 모드: 검증된 이메일로만 발송 가능"
echo "⚠️  일일 200개, 초당 1개 제한"
echo "⚠️  수신 메일함에서 스팸함도 확인"
echo "⚠️  AWS 비용 모니터링 필수"