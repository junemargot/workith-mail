# 📧 Workith Mail - Google OAuth2 로그인 가이드

## 🆕 초기화 후 첫 로그인

### 1. 웹 접속
- URL: https://dev.workith.com
- Chrome, Safari, Firefox 등 최신 브라우저 사용 권장

### 2. Google 로그인
1. **"Sign in with Google"** 버튼 클릭
2. Google 계정 선택 화면에서 **joonsung.um@gmail.com** 선택
3. 권한 요청 화면이 나타나면 **"허용"** 클릭

### 3. 첫 로그인 시 자동 처리
- 새 사용자 자동 생성 (joonsung.um@workith.com)
- 기본 메일함 자동 생성:
  - 받은편지함 (INBOX)
  - 보낸메일함 (SENT)
  - 임시보관함 (DRAFT)
  - 휴지통 (TRASH)
  - 스팸메일함 (SPAM)

## ✅ 로그인 성공 확인

### 정상 로그인 시:
1. 자동으로 받은편지함으로 이동
2. 상단에 사용자 이름 표시: "Joonsung Um"
3. 좌측 메뉴에서 메일함 목록 확인 가능

### 데이터베이스 확인:
```bash
# EC2 서버 접속
ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@43.200.102.221

# 새로 생성된 사용자 확인
sudo docker exec workith-mail-postgres psql -U mail_user -d mail_db -c "
SELECT id, email, name, created_at 
FROM users 
WHERE email LIKE '%joonsung%';"

# 생성된 메일함 확인
sudo docker exec workith-mail-postgres psql -U mail_user -d mail_db -c "
SELECT m.name, m.type, u.email 
FROM mailboxes m 
JOIN users u ON m.user_id = u.id 
WHERE u.email = 'joonsung.um@workith.com';"
```

## 📬 이메일 수신 테스트

### 테스트 이메일 전송:
```bash
cd /Users/joonsung.um/dev/workith/workith-mail/aws-lambda
source venv/bin/activate
python send-test-email-to-joonsung.py
```

### 수신 확인:
1. 웹 인터페이스 새로고침 (F5)
2. 받은편지함에서 새 메일 확인
3. 메일 클릭하여 상세 내용 확인

## 🔧 문제 해결

### 로그인 실패 시:
1. **401 Unauthorized**
   - 브라우저 쿠키/캐시 삭제
   - 시크릿 모드에서 재시도
   - Backend 로그 확인

2. **502 Bad Gateway**
   - Backend가 아직 시작 중
   - 1-2분 후 재시도

3. **NonUniqueResultException**
   - 데이터베이스 중복 문제
   - 이미 해결됨 (테이블 초기화 완료)

### Backend 상태 확인:
```bash
ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@43.200.102.221
sudo docker ps | grep backend
sudo docker logs workith-mail-backend --tail 50
```

## 📊 시스템 상태

- ✅ **데이터베이스**: 초기화 완료
- ✅ **Backend**: 재시작 중
- ✅ **OAuth2 설정**: 정상
- ✅ **이메일 수신 시스템**: 정상 작동

## 🎉 준비 완료!

테이블이 초기화되었으므로 Google 로그인 시 새로운 사용자가 자동으로 생성됩니다.
이제 OAuth2 로그인 오류 없이 정상적으로 사용할 수 있습니다!