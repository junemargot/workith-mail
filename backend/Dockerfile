# Workith Mail Backend - AWS Dev Environment Dockerfile
# Java 17 + Spring Boot 3.1 멀티스테이지 빌드 구성
# 비용 최적화를 위한 최소 이미지 사이즈 구성

# Build Stage: Gradle을 사용한 애플리케이션 빌드
# gradle:8.5-jdk17 이미지는 ARM64와 AMD64 모두 지원
FROM gradle:8.5-jdk17 AS builder

# 작업 디렉토리 설정
WORKDIR /app

# Gradle 래퍼와 빌드 스크립트 복사 (캐시 최적화)
COPY gradlew gradlew.bat build.gradle settings.gradle ./
COPY gradle gradle

# 의존성 다운로드 (캐시 활용을 위해 소스 코드보다 먼저 실행)
RUN ./gradlew dependencies --no-daemon

# 소스 코드 복사
COPY src src

# 애플리케이션 빌드 (테스트 제외로 빌드 시간 단축)
RUN ./gradlew bootJar --no-daemon -x test

# Runtime Stage: 최소한의 JRE로 실행 환경 구성
# eclipse-temurin:17-jre 이미지는 ARM64와 AMD64 모두 지원
FROM eclipse-temurin:17-jre

# 운영 환경 설정
ENV SPRING_PROFILES_ACTIVE=dev
ENV JAVA_OPTS="-Xms256m -Xmx512m -XX:+UseG1GC"

# 애플리케이션 사용자 생성 (보안 강화)
# eclipse-temurin 이미지는 이미 UID/GID 1000을 ubuntu 사용자가 사용 중
# 따라서 1001을 사용하여 충돌 방지
RUN groupadd -g 1001 workith && \
    useradd -u 1001 -g workith -m -s /bin/bash workith

# 작업 디렉토리 설정
WORKDIR /app

# 로그 디렉토리 생성 및 권한 설정
RUN mkdir -p /app/logs && \
    chown -R workith:workith /app

# 빌드된 JAR 파일 복사
COPY --from=builder --chown=workith:workith /app/build/libs/*.jar app.jar

# curl 설치 (헬스체크용) - root 권한으로 설치
RUN apt-get update && apt-get install -y --no-install-recommends curl && \
    rm -rf /var/lib/apt/lists/*

# 비권한 사용자로 전환
USER workith

# 헬스 체크 설정 (AWS ELB 타겟 그룹 연동)
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
    CMD curl -f http://localhost:8082/actuator/health || exit 1

# 애플리케이션 포트 노출
EXPOSE 8082

# 애플리케이션 실행
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]

# 메타데이터 라벨
LABEL maintainer="Workith Mail Team"
LABEL version="1.0.0"
LABEL description="Workith Mail Backend - Enterprise Email System"
LABEL environment="development"