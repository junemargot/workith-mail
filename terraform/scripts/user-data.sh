#!/bin/bash

# Workith Mail - EC2 인스턴스 초기 설정 스크립트
# Amazon Linux 2023 ARM64 최적화 설정

set -e

# 변수 설정
PROJECT_NAME="${project_name}"
ENVIRONMENT="${environment}"
LOG_FILE="/var/log/user-data.log"

# 로그 함수
log() {
    echo "$(date '+%Y-%m-%d %H:%M:%S') - $1" | tee -a "$LOG_FILE"
}

log "=== Workith Mail 서버 초기 설정 시작 ==="

# 시스템 패키지 업데이트
log "시스템 패키지 업데이트 중..."
dnf update -y

# 필수 패키지 설치
log "필수 패키지 설치 중..."
dnf install -y \
    docker \
    git \
    curl \
    wget \
    unzip \
    htop \
    tree \
    vim \
    openssl \
    certbot \
    python3-certbot-nginx \
    fail2ban \
    amazon-cloudwatch-agent \
    collectd \
    nginx

# Docker 서비스 시작 및 활성화
log "Docker 서비스 설정 중..."
systemctl start docker
systemctl enable docker

# ec2-user를 docker 그룹에 추가
usermod -a -G docker ec2-user

# Docker Compose 설치 (최신 버전)
log "Docker Compose 설치 중..."
DOCKER_COMPOSE_VERSION=$(curl -s https://api.github.com/repos/docker/compose/releases/latest | grep 'tag_name' | cut -d'"' -f4)
curl -L "https://github.com/docker/compose/releases/download/$DOCKER_COMPOSE_VERSION/docker-compose-$(uname -s)-$(uname -m)" -o /usr/local/bin/docker-compose
chmod +x /usr/local/bin/docker-compose
ln -sf /usr/local/bin/docker-compose /usr/bin/docker-compose

# AWS CLI 업데이트 (최신 버전)
log "AWS CLI 업데이트 중..."
curl "https://awscli.amazonaws.com/awscli-exe-linux-aarch64.zip" -o "awscliv2.zip"
unzip awscliv2.zip
./aws/install --update
rm -rf awscliv2.zip aws

# 애플리케이션 디렉토리 생성
log "애플리케이션 디렉토리 설정 중..."
mkdir -p /opt/workith-mail
mkdir -p /opt/workith-mail/logs
mkdir -p /opt/workith-mail/data
mkdir -p /opt/workith-mail/ssl
mkdir -p /opt/workith-mail/nginx
mkdir -p /opt/workith-mail/monitoring

# 권한 설정
chown -R ec2-user:ec2-user /opt/workith-mail

# Swap 파일 생성 (메모리 부족 방지)
log "Swap 파일 생성 중..."
if [ ! -f /swapfile ]; then
    dd if=/dev/zero of=/swapfile bs=1M count=1024
    chmod 600 /swapfile
    mkswap /swapfile
    swapon /swapfile
    echo '/swapfile swap swap defaults 0 0' >> /etc/fstab
fi

# 방화벽 설정 (firewalld 대신 iptables 사용)
log "방화벽 기본 설정 중..."
systemctl stop firewalld
systemctl disable firewalld

# Fail2ban 설정
log "Fail2ban 보안 설정 중..."
cat > /etc/fail2ban/jail.local << 'EOF'
[DEFAULT]
bantime = 3600
findtime = 600
maxretry = 3

[sshd]
enabled = true
port = ssh
logpath = /var/log/secure
EOF

systemctl start fail2ban
systemctl enable fail2ban

# 시스템 리소스 모니터링 설정
log "CloudWatch Agent 설정 중..."
cat > /opt/aws/amazon-cloudwatch-agent/etc/amazon-cloudwatch-agent.json << 'EOF'
{
    "agent": {
        "metrics_collection_interval": 300,
        "run_as_user": "root"
    },
    "metrics": {
        "namespace": "WorkithMail/EC2",
        "metrics_collected": {
            "cpu": {
                "measurement": ["cpu_usage_idle", "cpu_usage_iowait", "cpu_usage_user", "cpu_usage_system"],
                "metrics_collection_interval": 300
            },
            "disk": {
                "measurement": ["used_percent"],
                "metrics_collection_interval": 300,
                "resources": ["*"]
            },
            "diskio": {
                "measurement": ["io_time"],
                "metrics_collection_interval": 300,
                "resources": ["*"]
            },
            "mem": {
                "measurement": ["mem_used_percent"],
                "metrics_collection_interval": 300
            },
            "netstat": {
                "measurement": ["tcp_established", "tcp_time_wait"],
                "metrics_collection_interval": 300
            }
        }
    },
    "logs": {
        "logs_collected": {
            "files": {
                "collect_list": [
                    {
                        "file_path": "/var/log/messages",
                        "log_group_name": "/aws/ec2/workith-mail/system",
                        "log_stream_name": "{instance_id}/messages"
                    },
                    {
                        "file_path": "/var/log/secure",
                        "log_group_name": "/aws/ec2/workith-mail/security",
                        "log_stream_name": "{instance_id}/secure"
                    },
                    {
                        "file_path": "/opt/workith-mail/logs/*.log",
                        "log_group_name": "/aws/ec2/workith-mail/application",
                        "log_stream_name": "{instance_id}/application"
                    }
                ]
            }
        }
    }
}
EOF

# CloudWatch Agent 시작
/opt/aws/amazon-cloudwatch-agent/bin/amazon-cloudwatch-agent-ctl \
    -a fetch-config \
    -m ec2 \
    -s \
    -c file:/opt/aws/amazon-cloudwatch-agent/etc/amazon-cloudwatch-agent.json

# 로그 로테이션 설정
log "로그 로테이션 설정 중..."
cat > /etc/logrotate.d/workith-mail << 'EOF'
/opt/workith-mail/logs/*.log {
    daily
    rotate 7
    compress
    delaycompress
    missingok
    notifempty
    copytruncate
}
EOF

# 시스템 최적화 설정
log "시스템 성능 최적화 설정 중..."
cat >> /etc/sysctl.conf << 'EOF'
# Workith Mail 최적화 설정
vm.swappiness=10
vm.dirty_ratio=15
vm.dirty_background_ratio=5
net.core.somaxconn=65535
net.core.netdev_max_backlog=5000
net.ipv4.tcp_max_syn_backlog=65535
net.ipv4.tcp_fin_timeout=30
net.ipv4.tcp_keepalive_time=1200
net.ipv4.tcp_max_tw_buckets=400000
net.ipv4.tcp_tw_reuse=1
net.ipv4.ip_local_port_range=9000 65535
EOF

sysctl -p

# 파일 디스크립터 제한 증가
cat >> /etc/security/limits.conf << 'EOF'
* soft nofile 65535
* hard nofile 65535
EOF

# cron 작업 설정 (Docker 컨테이너 헬스 체크)
log "cron 작업 설정 중..."
cat > /etc/cron.d/workith-mail << 'EOF'
# Workith Mail 자동 관리 작업
# 5분마다 Docker 컨테이너 상태 확인
*/5 * * * * ec2-user /opt/workith-mail/scripts/health-check.sh

# 매일 자정 로그 정리
0 0 * * * root find /opt/workith-mail/logs -name "*.log" -mtime +7 -delete

# 매주 일요일 Docker 이미지 정리
0 3 * * 0 ec2-user docker system prune -f
EOF

# 헬스 체크 스크립트 생성
log "헬스 체크 스크립트 생성 중..."
mkdir -p /opt/workith-mail/scripts
cat > /opt/workith-mail/scripts/health-check.sh << 'EOF'
#!/bin/bash
# Workith Mail Docker 컨테이너 헬스 체크

LOG_FILE="/opt/workith-mail/logs/health-check.log"
DATE=$(date '+%Y-%m-%d %H:%M:%S')

# 로그 함수
log() {
    echo "[$DATE] $1" >> "$LOG_FILE"
}

# Docker 서비스 상태 확인
if ! systemctl is-active --quiet docker; then
    log "ERROR: Docker service is not running. Attempting to start..."
    systemctl start docker
    if [ $? -eq 0 ]; then
        log "INFO: Docker service started successfully"
    else
        log "ERROR: Failed to start Docker service"
        exit 1
    fi
fi

# Docker Compose 파일 존재 확인
if [ -f "/opt/workith-mail/docker-compose.aws-dev.yml" ]; then
    cd /opt/workith-mail
    
    # 중지된 컨테이너 확인 및 재시작
    STOPPED_CONTAINERS=$(docker-compose -f docker-compose.aws-dev.yml ps -q --filter "status=exited")
    
    if [ ! -z "$STOPPED_CONTAINERS" ]; then
        log "WARNING: Found stopped containers. Attempting to restart..."
        docker-compose -f docker-compose.aws-dev.yml up -d
        log "INFO: Containers restarted"
    fi
    
    # 메모리 사용량 확인 (80% 이상시 경고)
    MEMORY_USAGE=$(free | grep Mem | awk '{printf "%.0f", $3/$2 * 100.0}')
    if [ "$MEMORY_USAGE" -gt 80 ]; then
        log "WARNING: High memory usage: $MEMORY_USAGE%"
    fi
    
    # 디스크 사용량 확인 (85% 이상시 경고)
    DISK_USAGE=$(df / | tail -1 | awk '{print $5}' | sed 's/%//')
    if [ "$DISK_USAGE" -gt 85 ]; then
        log "WARNING: High disk usage: $DISK_USAGE%"
    fi
fi
EOF

chmod +x /opt/workith-mail/scripts/health-check.sh

# SSL 인증서 자동 갱신 설정
log "SSL 인증서 자동 갱신 설정 중..."
cat > /etc/cron.d/certbot << 'EOF'
# Let's Encrypt SSL 인증서 자동 갱신
0 12 * * * root certbot renew --quiet --post-hook "systemctl reload nginx"
EOF

# SSH 보안 강화
log "SSH 보안 설정 강화 중..."
sed -i 's/#PermitRootLogin yes/PermitRootLogin no/' /etc/ssh/sshd_config
sed -i 's/#PasswordAuthentication yes/PasswordAuthentication no/' /etc/ssh/sshd_config
systemctl restart sshd

# 부팅 완료 신호 생성
log "부팅 완료 신호 생성 중..."
touch /opt/workith-mail/.bootstrap-complete

# 인스턴스 태그 업데이트 (초기화 완료 표시)
INSTANCE_ID=$(curl -s http://169.254.169.254/latest/meta-data/instance-id)
aws ec2 create-tags \
    --region ap-northeast-2 \
    --resources "$INSTANCE_ID" \
    --tags Key=BootstrapStatus,Value=Complete \
           Key=LastBootstrapTime,Value="$(date -u +%Y-%m-%dT%H:%M:%SZ)"

log "=== Workith Mail 서버 초기 설정 완료 ==="
log "서버가 준비되었습니다. 애플리케이션 배포를 시작할 수 있습니다."

# 사용자에게 접속 정보 표시
cat > /etc/motd << 'EOF'
===================================
  Workith Mail Development Server
===================================

서버 정보:
- 프로젝트: Workith Mail
- 환경: Development
- 인스턴스: Amazon Linux 2023 ARM64

유용한 명령어:
- 애플리케이션 로그: sudo tail -f /opt/workith-mail/logs/*.log
- Docker 상태 확인: docker-compose -f /opt/workith-mail/docker-compose.aws-dev.yml ps
- 시스템 모니터링: htop
- 헬스 체크: /opt/workith-mail/scripts/health-check.sh

문서 위치: /opt/workith-mail/README.md
===================================
EOF

log "MOTD 설정 완료"