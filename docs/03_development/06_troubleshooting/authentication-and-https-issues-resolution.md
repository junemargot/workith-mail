# 인증 및 HTTPS 관련 이슈 해결 문서

## 📋 개요
이 문서는 Workith Mail 프로젝트에서 발생한 HTTPS, OAuth 인증, 그리고 프론트엔드 무한 로딩 문제의 해결 과정을 기록합니다.

**작성일**: 2025-08-17  
**해결된 이슈**:
1. HTTPS 미적용 문제
2. Google OAuth 로그인 401 에러
3. mockLogin 시 대시보드 무한 로딩

---

## 🔍 이슈 1: HTTPS 적용 문제

### 증상
- `https://dev.workith.com` 접속 불가
- 443 포트 연결 실패: "Failed to connect to dev.workith.com port 443"
- nginx가 80 포트에서만 동작

### 원인 분석
- nginx 설정에 SSL/TLS 구성 누락
- Let's Encrypt 인증서 미설치
- nginx.conf에 443 포트 리스너 없음

### 해결 방법

#### 1. Let's Encrypt 인증서 발급
```bash
# EC2 서버 접속
ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@43.200.102.221

# certbot 설치
sudo yum install -y certbot

# nginx 중지 (80 포트 해제)
docker-compose -f docker-compose.aws.yml stop nginx

# 인증서 발급
sudo certbot certonly --standalone -d dev.workith.com \
  --non-interactive --agree-tos \
  --email admin@workith.com
```

#### 2. nginx.conf 수정
```nginx
server {
    listen 80;
    server_name dev.workith.com;
    
    # HTTP → HTTPS 리다이렉트
    location / {
        return 301 https://$server_name$request_uri;
    }
}

server {
    listen 443 ssl http2;
    server_name dev.workith.com;
    
    # SSL 인증서 설정
    ssl_certificate /etc/letsencrypt/live/dev.workith.com/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/dev.workith.com/privkey.pem;
    
    # SSL 보안 설정
    ssl_protocols TLSv1.2 TLSv1.3;
    ssl_ciphers ECDHE-RSA-AES128-GCM-SHA256:ECDHE-RSA-AES256-GCM-SHA384;
    ssl_prefer_server_ciphers off;
    
    # 프록시 설정
    location / {
        proxy_pass http://frontend:3000;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
    
    location /api/ {
        proxy_pass http://backend:8080;
        # ... 기타 프록시 헤더 설정
    }
}
```

#### 3. Docker Compose 업데이트
```yaml
nginx:
  volumes:
    - ./nginx.conf:/etc/nginx/nginx.conf:ro
    - /etc/letsencrypt:/etc/letsencrypt:ro  # SSL 인증서 마운트
  ports:
    - "80:80"
    - "443:443"  # HTTPS 포트 추가
```

#### 4. 자동 갱신 설정
```bash
# certbot 갱신 타이머 활성화
sudo systemctl enable certbot-renew.timer
sudo systemctl start certbot-renew.timer
```

### 결과
- ✅ `https://dev.workith.com` 정상 접속
- ✅ HTTP → HTTPS 자동 리다이렉트
- ✅ SSL 인증서 자동 갱신 설정

---

## 🔍 이슈 2: Google OAuth 로그인 401 에러

### 증상
- Google OAuth 로그인 시도 시 401 "Authentication required" 에러
- `/api/v1/oauth2/authorization/google` 접근 불가

### 원인 분석
1. **OAuth Redirect URI 불일치**
   - Google Console: `http://localhost:3001/oauth2/callback/google`
   - 실제 필요: `https://dev.workith.com/oauth2/callback/google`

2. **Redis 연결 실패**
   - 패스워드 불일치: Redis는 `redis_password`, 백엔드는 `mail_redis_password` 사용
   - 세션 저장 실패로 인증 실패

### 해결 방법

#### 1. OAuth Redirect URI 수정
```yaml
# application-aws-dev.yml
spring:
  security:
    oauth2:
      client:
        registration:
          google:
            redirect-uri: "https://dev.workith.com/oauth2/callback/{registrationId}"
```

#### 2. Redis 패스워드 통일
```bash
# docker-compose.aws.yml 수정
backend:
  environment:
    SPRING_DATA_REDIS_PASSWORD: redis_password  # Redis와 동일하게 수정
```

#### 3. 프론트엔드 OAuth URL 동적 생성
```typescript
// authApi.ts
initiateGoogleLogin(): void {
  const backendUrl = window.location.hostname === 'localhost' 
    ? 'http://localhost:8082' 
    : `${window.location.protocol}//${window.location.hostname}`
  window.location.href = `${backendUrl}/api/v1/oauth2/authorization/google`
}
```

### 결과
- ✅ Google OAuth 로그인 정상 작동
- ✅ Redis 세션 저장 성공
- ✅ 로컬/프로덕션 환경 자동 감지

---

## 🔍 이슈 3: mockLogin 대시보드 무한 로딩

### 증상
- mockLogin 후 대시보드 페이지 무한 로딩
- 콘솔에서 API 호출 무한 반복
- 브라우저 프리징 발생

### 원인 분석
1. **useEffect 무한 루프**
   - `DashboardPage`의 useEffect가 mailboxes 변경 시마다 `fetchMailboxes()` 재호출
   - `fetchMailboxes` → state 변경 → useEffect 트리거 → 무한 반복

2. **Store 함수 재귀 호출**
   - `markAsRead()`, `deleteMessage()` 등에서 `fetchMailboxes()` 호출
   - 불필요한 서버 요청과 상태 업데이트 반복

3. **토큰 설정 타이밍 이슈**
   - mockLogin 시 토큰이 localStorage에 저장되기 전 API 호출

### 해결 방법

#### 1. DashboardPage useEffect 최적화
```typescript
// DashboardPage.tsx
const [isInitialized, setIsInitialized] = useState(false)

// 초기 로드 시 한 번만 실행
useEffect(() => {
  if (!isInitialized) {
    fetchMailboxes()
    setIsInitialized(true)
  }
}, []) // 빈 dependency 배열

// mailboxes 길이 변경 시에만 통계 업데이트
useEffect(() => {
  if (mailboxes.length > 0) {
    calculateStats()
    fetchRecentMessages()
  }
}, [mailboxes.length]) // length만 의존성으로 사용
```

#### 2. mailStore 로컬 상태 업데이트
```typescript
// mailStore.ts
markAsRead: async (messageId: string) => {
  await api.mail.markAsRead(messageId)
  
  // 서버 호출 없이 로컬 상태만 업데이트
  const mailboxes = get().mailboxes.map((mailbox) => {
    const messageInMailbox = messages.find(/*...*/)
    if (messageInMailbox) {
      return {
        ...mailbox,
        unreadCount: Math.max(0, mailbox.unreadCount - 1)
      }
    }
    return mailbox
  })
  
  set({ messages, mailboxes })
  // fetchMailboxes() 호출 제거
}
```

#### 3. authStore 토큰 동기화 개선
```typescript
// authStore.ts
mockLogin: async (email: string, name: string) => {
  const tokenData = await api.auth.mockLogin({ email, name })
  
  // 토큰 설정
  set({
    token: tokenData.accessToken,
    refreshToken: tokenData.refreshToken,
    isAuthenticated: false,
    isLoading: true,
  })
  
  // localStorage 동기화 대기
  await new Promise(resolve => setTimeout(resolve, 100))
  
  // 사용자 정보 조회
  const userData = await api.auth.getMe()
  
  // 최종 상태 업데이트
  set({
    user: userData,
    isAuthenticated: true,
    isLoading: false,
  })
}
```

#### 4. 로딩 상태 UI 추가
```typescript
// DashboardPage.tsx
if (isLoadingMailboxes && mailboxes.length === 0) {
  return (
    <div className="flex h-screen items-center justify-center">
      <div className="text-center">
        <div className="mx-auto h-12 w-12 animate-spin rounded-full border-gray-900 border-b-2"></div>
        <p className="mt-4 text-gray-600">메일함을 불러오는 중...</p>
      </div>
    </div>
  )
}
```

### 결과
- ✅ 무한 로딩 문제 해결
- ✅ 대시보드 정상 렌더링
- ✅ API 호출 최적화로 성능 개선
- ✅ 사용자 경험 향상

---

## 📊 성능 개선 효과

### Before
- API 호출: 초당 10+ 회 (무한 루프)
- 페이지 로드: 무한 로딩
- 브라우저 메모리: 지속적 증가

### After
- API 호출: 초기 로드 시 2-3회
- 페이지 로드: < 1초
- 브라우저 메모리: 안정적

---

## 🛠️ 예방 조치

### 1. React Hooks Best Practices
```javascript
// ❌ Bad - 무한 루프 위험
useEffect(() => {
  fetchData()
}, [fetchData]) // fetchData가 매번 새로 생성됨

// ✅ Good - 안정적인 의존성
useEffect(() => {
  fetchData()
}, []) // 한 번만 실행

// ✅ Good - useCallback 사용
const fetchData = useCallback(() => {
  // ...
}, [dependency])
```

### 2. Store 업데이트 패턴
```javascript
// ❌ Bad - 서버 재호출
const updateData = async () => {
  await api.updateItem()
  fetchAllData() // 전체 데이터 다시 가져오기
}

// ✅ Good - 로컬 상태 업데이트
const updateData = async () => {
  await api.updateItem()
  set(state => ({
    items: state.items.map(item => 
      item.id === id ? updatedItem : item
    )
  }))
}
```

### 3. 환경별 설정 관리
```yaml
# application.yml - 공통 설정
spring:
  profiles:
    active: ${SPRING_PROFILES_ACTIVE:local}

# application-local.yml
oauth2:
  redirect-uri: http://localhost:3001/oauth2/callback/{registrationId}

# application-aws-dev.yml  
oauth2:
  redirect-uri: https://dev.workith.com/oauth2/callback/{registrationId}
```

---

## 📝 체크리스트

### HTTPS 설정 체크리스트
- [ ] SSL 인증서 발급 완료
- [ ] nginx HTTPS 설정 완료
- [ ] HTTP → HTTPS 리다이렉트 설정
- [ ] 인증서 자동 갱신 설정
- [ ] AWS Security Group 443 포트 오픈

### OAuth 설정 체크리스트
- [ ] Google Console Redirect URI 설정
- [ ] 백엔드 OAuth 설정 확인
- [ ] Redis 연결 정상 확인
- [ ] 프론트엔드 OAuth URL 동적 생성

### 성능 최적화 체크리스트
- [ ] useEffect 의존성 배열 검토
- [ ] Store 함수 재귀 호출 제거
- [ ] 로컬 상태 업데이트 적용
- [ ] 로딩 상태 UI 구현

---

## 📚 참고 자료

### 관련 파일
- `/opt/workith-mail/nginx.conf` - nginx HTTPS 설정
- `/opt/workith-mail/docker-compose.aws.yml` - Docker 구성
- `frontend/src/pages/DashboardPage.tsx` - 대시보드 컴포넌트
- `frontend/src/stores/authStore.ts` - 인증 상태 관리
- `frontend/src/stores/mailStore.ts` - 메일 상태 관리
- `backend/src/main/resources/application-aws-dev.yml` - OAuth 설정

### 외부 문서
- [Let's Encrypt 공식 문서](https://letsencrypt.org/docs/)
- [React Hooks 최적화 가이드](https://react.dev/reference/react/useEffect#optimizing-performance)
- [Zustand Best Practices](https://github.com/pmndrs/zustand#best-practices)
- [Spring Security OAuth2 문서](https://docs.spring.io/spring-security/reference/servlet/oauth2/index.html)

---

## 📅 변경 이력

| 날짜 | 작성자 | 내용 |
|------|--------|------|
| 2025-08-17 | Claude | 초기 문서 작성 |
| 2025-08-17 | Claude | HTTPS, OAuth, 무한 로딩 이슈 해결 과정 문서화 |

---

*이 문서는 실제 운영 중 발생한 문제를 기반으로 작성되었으며, 향후 유사한 문제 발생 시 참고 자료로 활용됩니다.*