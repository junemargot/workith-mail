# Workith Mail Frontend - AWS Dev Environment Dockerfile
# React 18 + TypeScript + Vite 멀티스테이지 빌드 구성
# nginx 정적 파일 서빙으로 비용 최적화

# Build Stage: Node.js 환경에서 React 애플리케이션 빌드
FROM node:18-alpine AS builder

# pnpm 설치 (패키지 매니저)
RUN npm install -g pnpm

# 작업 디렉토리 설정
WORKDIR /app

# 패키지 파일 복사 (캐시 최적화)
COPY package.json pnpm-lock.yaml ./

# 의존성 설치
RUN pnpm install --frozen-lockfile

# 소스 코드 복사
COPY . .

# 개발 환경용 API 엔드포인트 설정
ENV VITE_API_BASE_URL=https://dev.workith.com/api/v1
ENV VITE_WS_URL=wss://dev.workith.com/ws

# 애플리케이션 빌드
RUN pnpm run build

# Runtime Stage: nginx 알파인으로 정적 파일 서빙
FROM nginx:1.25-alpine

# nginx 설정 파일 복사
COPY --from=builder /app/dist /usr/share/nginx/html

# nginx 커스텀 설정 복사 (SPA 라우팅 지원)
COPY nginx.conf /etc/nginx/nginx.conf

# nginx 캐시 디렉토리 권한 설정 (root로 실행하므로 필요 없음)
RUN mkdir -p /var/log/nginx /var/cache/nginx && \
    chown -R nginx:nginx /var/log/nginx /var/cache/nginx && \
    chown -R nginx:nginx /usr/share/nginx/html

# 헬스 체크 설정
HEALTHCHECK --interval=30s --timeout=10s --start-period=30s --retries=3 \
    CMD wget --no-verbose --tries=1 --spider http://localhost:3000/ || exit 1

# 포트 노출
EXPOSE 3000

# nginx 실행 (root로 실행하여 권한 문제 방지)
CMD ["nginx", "-g", "daemon off;"]

# 메타데이터 라벨
LABEL maintainer="Workith Mail Team"
LABEL version="1.0.0"
LABEL description="Workith Mail Frontend - React SPA"
LABEL environment="development"
