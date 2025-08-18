#!/bin/bash
# EC2 인스턴스 초기 설정 스크립트

set -e

echo "=== Workith Mail EC2 Setup Script ==="
echo "Starting at: $(date)"

# 1. 시스템 업데이트
echo "1. Updating system packages..."
sudo yum update -y

# 2. Docker 설치 확인 및 설치
echo "2. Checking Docker installation..."
if ! command -v docker &> /dev/null; then
    echo "Installing Docker..."
    sudo yum install -y docker
    sudo systemctl start docker
    sudo systemctl enable docker
    sudo usermod -a -G docker ec2-user
    echo "Docker installed successfully"
else
    echo "Docker is already installed"
fi

# 3. Docker Compose 설치 확인 및 설치
echo "3. Checking Docker Compose installation..."
if ! command -v docker-compose &> /dev/null; then
    echo "Installing Docker Compose..."
    sudo curl -L "https://github.com/docker/compose/releases/download/v2.23.0/docker-compose-$(uname -s)-$(uname -m)" -o /usr/local/bin/docker-compose
    sudo chmod +x /usr/local/bin/docker-compose
    sudo ln -s /usr/local/bin/docker-compose /usr/bin/docker-compose
    echo "Docker Compose installed successfully"
else
    echo "Docker Compose is already installed"
fi

# 4. Git 설치 확인
echo "4. Checking Git installation..."
if ! command -v git &> /dev/null; then
    echo "Installing Git..."
    sudo yum install -y git
else
    echo "Git is already installed"
fi

# 5. 프로젝트 디렉토리 생성 및 클론
echo "5. Setting up project directory..."
if [ ! -d "/opt/workith-mail" ]; then
    echo "Cloning repository..."
    sudo mkdir -p /opt
    cd /opt
    sudo git clone https://github.com/yegadev/workith-mail.git
    sudo chown -R ec2-user:ec2-user /opt/workith-mail
    echo "Repository cloned successfully"
else
    echo "Project directory already exists"
    cd /opt/workith-mail
    sudo chown -R ec2-user:ec2-user /opt/workith-mail
    git pull origin develop
fi

# 6. docker-compose.aws.yml 파일 생성
echo "6. Creating docker-compose.aws-dev.yml..."
cd /opt/workith-mail

cat > docker-compose.aws-dev.yml << 'EOF'
version: '3.8'

services:
  # PostgreSQL 데이터베이스
  postgres:
    image: postgres:15-alpine
    container_name: workith-mail-postgres
    environment:
      POSTGRES_DB: mail_db
      POSTGRES_USER: mail_user
      POSTGRES_PASSWORD: ${DB_PASSWORD:-mail_password}
    volumes:
      - postgres_data:/var/lib/postgresql/data
    ports:
      - "5432:5432"
    restart: unless-stopped
    networks:
      - workith-network

  # Redis 캐시 서버
  redis:
    image: redis:7-alpine
    container_name: workith-mail-redis
    command: redis-server --requirepass ${REDIS_PASSWORD:-redis_password}
    ports:
      - "6379:6379"
    restart: unless-stopped
    networks:
      - workith-network

  # MinIO 객체 저장소
  minio:
    image: minio/minio:latest
    container_name: workith-mail-minio
    command: server /data --console-address ":9001"
    environment:
      MINIO_ROOT_USER: ${MINIO_ACCESS_KEY:-minioadmin}
      MINIO_ROOT_PASSWORD: ${MINIO_SECRET_KEY:-minioadmin}
    volumes:
      - minio_data:/data
    ports:
      - "9000:9000"
      - "9001:9001"
    restart: unless-stopped
    networks:
      - workith-network

  # Backend 애플리케이션
  backend:
    image: 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-backend:latest
    container_name: workith-mail-backend
    environment:
      SPRING_PROFILES_ACTIVE: dev
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/mail_db
      SPRING_DATASOURCE_USERNAME: mail_user
      SPRING_DATASOURCE_PASSWORD: ${DB_PASSWORD:-mail_password}
      SPRING_REDIS_HOST: redis
      SPRING_REDIS_PASSWORD: ${REDIS_PASSWORD:-redis_password}
      MINIO_URL: http://minio:9000
      MINIO_ACCESS_KEY: ${MINIO_ACCESS_KEY:-minioadmin}
      MINIO_SECRET_KEY: ${MINIO_SECRET_KEY:-minioadmin}
      JWT_SECRET: ${JWT_SECRET:-your-secret-key}
    ports:
      - "8082:8082"
    depends_on:
      - postgres
      - redis
      - minio
    restart: unless-stopped
    networks:
      - workith-network

  # Frontend 애플리케이션
  frontend:
    image: 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com/workith-mail-frontend:latest
    container_name: workith-mail-frontend
    ports:
      - "3000:3000"
    depends_on:
      - backend
    restart: unless-stopped
    networks:
      - workith-network

  # Nginx 리버스 프록시
  nginx:
    image: nginx:alpine
    container_name: workith-mail-nginx
    volumes:
      - ./nginx.conf:/etc/nginx/nginx.conf:ro
    ports:
      - "80:80"
      - "443:443"
    depends_on:
      - backend
      - frontend
    restart: unless-stopped
    networks:
      - workith-network

volumes:
  postgres_data:
  minio_data:

networks:
  workith-network:
    driver: bridge
EOF

# 7. nginx.conf 파일 생성
echo "7. Creating nginx.conf..."
cat > nginx.conf << 'EOF'
events {
    worker_connections 1024;
}

http {
    upstream backend {
        server backend:8082;
    }

    upstream frontend {
        server frontend:3000;
    }

    server {
        listen 80;
        server_name dev.workith.com;

        # API 요청을 백엔드로 프록시
        location /api {
            proxy_pass http://backend;
            proxy_set_header Host $host;
            proxy_set_header X-Real-IP $remote_addr;
            proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
            proxy_set_header X-Forwarded-Proto $scheme;
        }

        # WebSocket 연결
        location /ws {
            proxy_pass http://backend;
            proxy_http_version 1.1;
            proxy_set_header Upgrade $http_upgrade;
            proxy_set_header Connection "upgrade";
            proxy_set_header Host $host;
        }

        # 프론트엔드 요청
        location / {
            proxy_pass http://frontend;
            proxy_set_header Host $host;
            proxy_set_header X-Real-IP $remote_addr;
            proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
            proxy_set_header X-Forwarded-Proto $scheme;
        }
    }
}
EOF

# 8. .env 파일 생성 (기본값)
echo "8. Creating .env file..."
if [ ! -f .env ]; then
    cat > .env << 'EOF'
# Database
DB_PASSWORD=mail_password_2024

# Redis
REDIS_PASSWORD=redis_password_2024

# MinIO
MINIO_ACCESS_KEY=minioadmin
MINIO_SECRET_KEY=minioadmin123

# JWT
JWT_SECRET=workith-mail-jwt-secret-key-2024

# Google OAuth (실제 값으로 교체 필요)
GOOGLE_CLIENT_ID=your-google-client-id
GOOGLE_CLIENT_SECRET=your-google-client-secret
EOF
    echo ".env file created with default values"
else
    echo ".env file already exists"
fi

# 9. ECR 로그인
echo "9. Logging in to ECR..."
aws ecr get-login-password --region ap-northeast-2 | docker login --username AWS --password-stdin 935827529759.dkr.ecr.ap-northeast-2.amazonaws.com

# 10. Docker 이미지 Pull
echo "10. Pulling Docker images..."
docker-compose -f docker-compose.aws.yml pull

# 11. Docker Compose 실행
echo "11. Starting services..."
docker-compose -f docker-compose.aws.yml up -d

# 12. 상태 확인
echo "12. Checking service status..."
sleep 10
docker-compose -f docker-compose.aws.yml ps

echo "=== Setup completed successfully! ==="
echo "Please check the following URLs:"
echo "- Application: http://$(curl -s http://169.254.169.254/latest/meta-data/public-ipv4)"
echo "- MinIO Console: http://$(curl -s http://169.254.169.254/latest/meta-data/public-ipv4):9001"
echo ""
echo "To view logs: docker-compose -f docker-compose.aws.yml logs -f"