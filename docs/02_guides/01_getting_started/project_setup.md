# 프로젝트 설정 가이드

## 문서 정보

- **작성일**: 2024-08-14
- **버전**: 1.0
- **상태**: 최신

## 1. 시스템 요구사항

### 1.1 하드웨어 요구사항

#### 1.1.1 개발 환경

| 구성 요소 | 최소 사양              | 권장 사양                 |
| --------- | ---------------------- | ------------------------- |
| CPU       | Intel i5 또는 AMD 동급 | Intel i7 또는 AMD Ryzen 7 |
| 메모리    | 16GB RAM               | 32GB RAM                  |
| 스토리지  | 500GB SSD              | 1TB NVMe SSD              |
| 네트워크  | 100Mbps                | 1Gbps                     |

#### 1.1.2 운영 환경

| 서버 유형 | CPU     | 메모리 | 스토리지  | 수량 |
| --------- | ------- | ------ | --------- | ---- |
| 웹 서버   | 8 Core  | 16GB   | 200GB SSD | 4대  |
| 앱 서버   | 16 Core | 32GB   | 500GB SSD | 6대  |
| DB 서버   | 32 Core | 64GB   | 2TB NVMe  | 3대  |
| 캐시 서버 | 16 Core | 64GB   | 1TB SSD   | 3대  |

### 1.2 소프트웨어 요구사항

#### 1.2.1 개발 도구

```bash
# 필수 설치 도구
- Java 17+ (OpenJDK 또는 Oracle JDK)
- Node.js 18+ (LTS 버전)
- Docker 24.0+
- Docker Compose 2.0+
- Git 2.30+
- Maven 3.8+
- PostgreSQL 14+ (로컬 개발용)
- Redis 7.0+

# 권장 IDE
- IntelliJ IDEA Ultimate
- Visual Studio Code
- DBeaver (DB 관리)
- Postman (API 테스트)
```

#### 1.2.2 런타임 환경

```yaml
Production_Runtime:
  Operating_System: Ubuntu 22.04 LTS
  Container_Runtime: Docker 24.0+
  Orchestration: Kubernetes 1.28+
  Java_Runtime: OpenJDK 17
  Node_Runtime: Node.js 18 LTS
  Database: PostgreSQL 14+
  Cache: Redis 7.0+
  Search: Elasticsearch 8.0+
  Message_Broker: Apache Kafka 3.5+
```

## 2. 개발 환경 구성

### 2.1 로컬 환경 설정

#### 2.1.1 Java 및 Maven 설정

```bash
# Java 17 설치 확인
java -version

# Maven 설치 확인
mvn -version

# 환경 변수 설정 (Linux/Mac)
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
export M2_HOME=/usr/share/maven
export PATH=$PATH:$M2_HOME/bin

# Windows의 경우
# JAVA_HOME: C:\Program Files\OpenJDK\jdk-17
# M2_HOME: C:\Program Files\Apache\maven
```

#### 2.1.2 Node.js 환경 설정

```bash
# Node.js 18 설치 확인
node --version
npm --version

# 글로벌 패키지 설치
npm install -g yarn
npm install -g @angular/cli
npm install -g create-react-app

# yarn 사용 권장
yarn --version
```

#### 2.1.3 Docker 환경 설정

```bash
# Docker 설치 확인
docker --version
docker-compose --version

# Docker 권한 설정 (Linux)
sudo usermod -aG docker $USER
newgrp docker

# Docker 서비스 시작
sudo systemctl start docker
sudo systemctl enable docker
```

### 2.2 프로젝트 클론 및 초기 설정

#### 2.2.1 Git 저장소 클론

```bash
# 프로젝트 클론
git clone https://github.com/workith/workith-mail.git
cd workith-mail

# 브랜치 확인
git branch -a

# 개발 브랜치로 전환
git checkout develop
```

#### 2.2.2 프로젝트 구조 이해

```
workith-mail/
├── backend/                    # Spring Boot 백엔드
│   ├── auth-service/          # 인증 서비스
│   ├── mail-service/          # 메일 코어 서비스
│   ├── user-service/          # 사용자 관리 서비스
│   ├── file-service/          # 파일 관리 서비스
│   ├── search-service/        # 검색 서비스
│   └── admin-service/         # 관리자 서비스
├── frontend/                   # React.js 프론트엔드
│   ├── web-app/               # 웹 애플리케이션
│   └── admin-console/         # 관리자 콘솔
├── mobile/                     # React Native 모바일 앱
├── desktop/                    # Electron 데스크톱 앱
├── infrastructure/             # 인프라 설정
│   ├── docker/                # Docker 설정
│   ├── kubernetes/            # K8s 매니페스트
│   └── monitoring/            # 모니터링 설정
├── docs/                       # 프로젝트 문서
└── scripts/                    # 유틸리티 스크립트
```

### 2.3 데이터베이스 설정

#### 2.3.1 PostgreSQL 설정

```bash
# Docker를 사용한 PostgreSQL 실행
docker run --name workith-postgres \
  -e POSTGRES_DB=workith_mail \
  -e POSTGRES_USER=workith \
  -e POSTGRES_PASSWORD=workith123! \
  -p 5432:5432 \
  -d postgres:14

# 데이터베이스 연결 확인
docker exec -it workith-postgres psql -U workith -d workith_mail
```

#### 2.3.2 Redis 설정

```bash
# Docker를 사용한 Redis 실행
docker run --name workith-redis \
  -p 6379:6379 \
  -d redis:7-alpine

# Redis 연결 확인
docker exec -it workith-redis redis-cli ping
```

#### 2.3.3 Elasticsearch 설정

```bash
# Docker를 사용한 Elasticsearch 실행
docker run --name workith-elasticsearch \
  -p 9200:9200 -p 9300:9300 \
  -e "discovery.type=single-node" \
  -e "ES_JAVA_OPTS=-Xms1g -Xmx1g" \
  -d elasticsearch:8.8.0

# Elasticsearch 연결 확인
curl http://localhost:9200
```

### 2.4 개발 환경 통합 설정

#### 2.4.1 Docker Compose 설정

```yaml
# docker-compose.dev.yml
version: "3.8"
services:
  postgres:
    image: postgres:14
    environment:
      POSTGRES_DB: workith_mail
      POSTGRES_USER: workith
      POSTGRES_PASSWORD: workith123!
    ports:
      - "5432:5432"
    volumes:
      - postgres_data:/var/lib/postgresql/data

  redis:
    image: redis:7-alpine
    ports:
      - "6379:6379"
    volumes:
      - redis_data:/data

  elasticsearch:
    image: elasticsearch:8.8.0
    environment:
      - discovery.type=single-node
      - ES_JAVA_OPTS=-Xms1g -Xmx1g
    ports:
      - "9200:9200"
      - "9300:9300"
    volumes:
      - es_data:/usr/share/elasticsearch/data

  kafka:
    image: confluentinc/cp-kafka:latest
    environment:
      KAFKA_ZOOKEEPER_CONNECT: zookeeper:2181
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://localhost:9092
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
    ports:
      - "9092:9092"
    depends_on:
      - zookeeper

  zookeeper:
    image: confluentinc/cp-zookeeper:latest
    environment:
      ZOOKEEPER_CLIENT_PORT: 2181
      ZOOKEEPER_TICK_TIME: 2000
    ports:
      - "2181:2181"

volumes:
  postgres_data:
  redis_data:
  es_data:
```

#### 2.4.2 환경 시작 스크립트

```bash
#!/bin/bash
# scripts/start-dev-env.sh

echo "🚀 워키드 메일 시스템 개발 환경 시작..."

# Docker Compose로 인프라 시작
docker-compose -f docker-compose.dev.yml up -d

# 서비스 헬스 체크
echo "⏳ 서비스 시작 대기 중..."
sleep 30

# PostgreSQL 연결 확인
until docker exec workith-postgres pg_isready -U workith; do
  echo "PostgreSQL 시작 대기 중..."
  sleep 2
done

# Redis 연결 확인
until docker exec workith-redis redis-cli ping; do
  echo "Redis 시작 대기 중..."
  sleep 2
done

# Elasticsearch 연결 확인
until curl -f http://localhost:9200; do
  echo "Elasticsearch 시작 대기 중..."
  sleep 5
done

echo "✅ 모든 서비스가 준비되었습니다!"
echo ""
echo "📊 서비스 접근 정보:"
echo "- PostgreSQL: localhost:5432 (workith/workith123!)"
echo "- Redis: localhost:6379"
echo "- Elasticsearch: http://localhost:9200"
echo "- Kafka: localhost:9092"
echo ""
echo "🛠️ 다음 단계:"
echo "1. 백엔드 서비스 시작: cd backend && ./start-services.sh"
echo "2. 프론트엔드 시작: cd frontend/web-app && yarn start"
```

## 3. IDE 설정

### 3.1 IntelliJ IDEA 설정

#### 3.1.1 프로젝트 가져오기

```
1. IntelliJ IDEA 실행
2. "Open or Import" 선택
3. 프로젝트 루트 디렉토리 선택
4. "Import project from external model" → "Maven" 선택
5. 기본 설정으로 진행
```

#### 3.1.2 필수 플러그인 설치

```
- Lombok
- Spring Boot
- Docker
- Kubernetes
- Database Navigator
- GitToolBox
- SonarLint
- Checkstyle-IDEA
```

#### 3.1.3 코드 스타일 설정

```xml
<!-- .editorconfig -->
root = true

[*]
charset = utf-8
end_of_line = lf
insert_final_newline = true
trim_trailing_whitespace = true

[*.java]
indent_style = space
indent_size = 4
max_line_length = 120

[*.{js,jsx,ts,tsx}]
indent_style = space
indent_size = 2
max_line_length = 100

[*.{yml,yaml}]
indent_style = space
indent_size = 2
```

### 3.2 Visual Studio Code 설정

#### 3.2.1 필수 확장 프로그램

```json
{
  "recommendations": [
    "vscjava.vscode-java-pack",
    "pivotal.vscode-spring-boot",
    "ms-vscode.vscode-typescript-next",
    "bradlc.vscode-tailwindcss",
    "esbenp.prettier-vscode",
    "ms-azuretools.vscode-docker",
    "ms-kubernetes-tools.vscode-kubernetes-tools"
  ]
}
```

#### 3.2.2 워크스페이스 설정

```json
{
  "editor.formatOnSave": true,
  "editor.codeActionsOnSave": {
    "source.organizeImports": true
  },
  "java.configuration.updateBuildConfiguration": "automatic",
  "typescript.preferences.importModuleSpecifier": "relative",
  "eslint.workingDirectories": ["frontend/web-app", "frontend/admin-console"]
}
```

## 4. 빌드 및 실행

### 4.1 백엔드 빌드

#### 4.1.1 전체 빌드

```bash
# 루트 디렉토리에서 전체 빌드
mvn clean install

# 특정 서비스 빌드
cd backend/auth-service
mvn clean install

# 테스트 제외 빌드
mvn clean install -DskipTests
```

#### 4.1.2 개별 서비스 실행

```bash
# 인증 서비스 실행
cd backend/auth-service
mvn spring-boot:run

# 또는 JAR 실행
java -jar target/auth-service-1.0.0.jar

# 프로필 지정 실행
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

#### 4.1.3 서비스 시작 스크립트

```bash
#!/bin/bash
# backend/start-services.sh

echo "🚀 백엔드 서비스 시작..."

# 서비스 시작 순서 (의존성 고려)
services=("auth-service" "user-service" "mail-service" "file-service" "search-service" "admin-service")

for service in "${services[@]}"; do
  echo "Starting $service..."
  cd $service
  nohup mvn spring-boot:run -Dspring-boot.run.profiles=dev > ../logs/$service.log 2>&1 &
  echo $! > ../logs/$service.pid
  cd ..
  sleep 10  # 서비스 간 시작 간격
done

echo "✅ 모든 백엔드 서비스가 시작되었습니다!"
echo "📄 로그 확인: tail -f backend/logs/*.log"
```

### 4.2 프론트엔드 빌드

#### 4.2.1 웹 애플리케이션

```bash
# 의존성 설치
cd frontend/web-app
yarn install

# 개발 서버 시작
yarn start

# 프로덕션 빌드
yarn build

# 테스트 실행
yarn test
```

#### 4.2.2 관리자 콘솔

```bash
# 의존성 설치
cd frontend/admin-console
yarn install

# 개발 서버 시작 (다른 포트)
yarn start --port 3001

# 빌드
yarn build
```

#### 4.2.3 환경 변수 설정

```bash
# frontend/web-app/.env.development
REACT_APP_API_BASE_URL=http://localhost:8080
REACT_APP_AUTH_SERVICE_URL=http://localhost:8081
REACT_APP_MAIL_SERVICE_URL=http://localhost:8082
REACT_APP_FILE_SERVICE_URL=http://localhost:8083
REACT_APP_SEARCH_SERVICE_URL=http://localhost:8084

# frontend/web-app/.env.production
REACT_APP_API_BASE_URL=https://api.workith-mail.com
REACT_APP_AUTH_SERVICE_URL=https://auth.workith-mail.com
REACT_APP_MAIL_SERVICE_URL=https://mail.workith-mail.com
```

## 5. 테스트 환경 설정

### 5.1 단위 테스트

```bash
# 백엔드 단위 테스트
cd backend
mvn test

# 특정 서비스 테스트
cd backend/auth-service
mvn test

# 테스트 커버리지 리포트
mvn jacoco:report
```

### 5.2 통합 테스트

```bash
# Testcontainers를 사용한 통합 테스트
cd backend
mvn verify -Pintegration-tests

# 프론트엔드 테스트
cd frontend/web-app
yarn test --coverage
```

### 5.3 E2E 테스트

```bash
# Playwright를 사용한 E2E 테스트
cd e2e-tests
npm install
npm run test

# 특정 테스트 스위트 실행
npm run test -- --grep "메일 송수신"
```

## 6. 디버깅 설정

### 6.1 백엔드 디버깅

```bash
# 디버그 모드로 Spring Boot 실행
mvn spring-boot:run -Dspring-boot.run.jvmArguments="-Xdebug -Xrunjdwp:transport=dt_socket,server=y,suspend=n,address=5005"

# IntelliJ에서 Remote Debug 설정
# Run → Edit Configurations → Remote JVM Debug
# Host: localhost, Port: 5005
```

### 6.2 프론트엔드 디버깅

```json
// .vscode/launch.json
{
  "version": "0.2.0",
  "configurations": [
    {
      "name": "Debug React App",
      "type": "node",
      "request": "launch",
      "cwd": "${workspaceFolder}/frontend/web-app",
      "runtimeExecutable": "yarn",
      "runtimeArgs": ["start"]
    }
  ]
}
```

## 7. 문제 해결

### 7.1 자주 발생하는 문제

#### 7.1.1 포트 충돌

```bash
# 포트 사용 중인 프로세스 확인
lsof -i :8080
netstat -tulpn | grep :8080

# 프로세스 종료
kill -9 <PID>
```

#### 7.1.2 메모리 부족

```bash
# Java 힙 메모리 설정
export JAVA_OPTS="-Xmx2g -Xms1g"

# Docker 메모리 할당 증가
docker update --memory 4g --memory-swap 4g <container_name>
```

#### 7.1.3 데이터베이스 연결 실패

```bash
# PostgreSQL 상태 확인
docker logs workith-postgres

# 연결 테스트
docker exec -it workith-postgres psql -U workith -d workith_mail -c "SELECT version();"
```

### 7.2 성능 최적화

#### 7.2.1 개발 환경 최적화

```bash
# Maven 병렬 빌드
mvn -T 4 clean install

# Yarn 빠른 설치
yarn install --frozen-lockfile --prefer-offline

# Docker 빌드 캐시 활용
docker build --cache-from workith/mail-service:latest .
```

## 8. 다음 단계

### 8.1 개발 환경 완료 체크리스트

- [ ] Java 17+ 설치 및 설정
- [ ] Node.js 18+ 설치 및 설정
- [ ] Docker 환경 구성
- [ ] 데이터베이스 서비스 실행
- [ ] 프로젝트 클론 및 빌드
- [ ] IDE 설정 및 플러그인 설치
- [ ] 백엔드 서비스 실행 확인
- [ ] 프론트엔드 애플리케이션 실행 확인
- [ ] 테스트 환경 동작 확인

### 8.2 추가 학습 자료

- [Spring Boot 공식 문서](https://spring.io/projects/spring-boot)
- [React 공식 문서](https://react.dev)
- [Docker 공식 문서](https://docs.docker.com)
- [PostgreSQL 공식 문서](https://www.postgresql.org/docs)
- [프로젝트 코딩 표준](../03_development/01_coding_conventions/java_coding_standards.md)

---

**문서 관리자**: [개발팀 리드]
**최종 수정일**: 2024-08-14
**관련 문서**: 개발 환경 가이드, 코딩 표준, API 문서
