#!/bin/bash

# Workith Mail - AWS EC2 서버 초기 설정 스크립트
# 새로운 EC2 인스턴스에서 실행하는 완전한 환경 설정

set -e

# 변수 설정
PROJECT_NAME="workith-mail"
ENVIRONMENT="dev"
REPOSITORY_URL="https://github.com/workith/workith-mail.git"
PROJECT_DIR="/opt/workith-mail"
USER="ec2-user"

# 색상 코드
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

# 로그 함수
log_info() {
    echo -e "${BLUE}[INFO]${NC} $(date '+%Y-%m-%d %H:%M:%S') - $1"
}

log_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $(date '+%Y-%m-%d %H:%M:%S') - $1"
}

log_warning() {
    echo -e "${YELLOW}[WARNING]${NC} $(date '+%Y-%m-%d %H:%M:%S') - $1"
}

log_error() {
    echo -e "${RED}[ERROR]${NC} $(date '+%Y-%m-%d %H:%M:%S') - $1"
}

error_exit() {
    log_error "$1"
    exit 1
}

# 루트 권한 확인
check_root() {
    if [ "$EUID" -ne 0 ]; then
        error_exit "이 스크립트는 root 권한으로 실행해야 합니다. sudo를 사용해주세요."
    fi
}

# 환경 정보 출력
show_system_info() {
    log_info "=== 시스템 정보 ==="
    echo "OS: $(cat /etc/os-release | grep PRETTY_NAME | cut -d= -f2 | tr -d '\"')"
    echo "Architecture: $(uname -m)"
    echo "Kernel: $(uname -r)"
    echo "Memory: $(free -h | awk '/^Mem:/ {print $2}')"
    echo "CPU Cores: $(nproc)"
    echo "Disk Space: $(df -h / | awk 'NR==2 {print $4 " available of " $2}')"
    echo ""
}

# 패키지 업데이트 및 필수 도구 설치
install_packages() {
    log_info "시스템 패키지 업데이트 및 필수 도구 설치 중..."
    
    # 패키지 목록 업데이트
    dnf update -y
    
    # 개발 도구 그룹 설치
    dnf groupinstall -y "Development Tools"
    
    # 필수 패키지 설치
    dnf install -y \
        git \
        curl \
        wget \
        unzip \
        htop \
        tree \
        vim \
        nano \
        jq \
        nc \
        telnet \
        openssl \
        ca-certificates \
        gnupg \
        lsb-release \
        firewalld \
        fail2ban \
        logrotate \
        crontabs \
        amazon-cloudwatch-agent \
        aws-cli
    
    log_success "필수 패키지 설치 완료"
}

# Docker 설치
install_docker() {
    log_info "Docker 설치 중..."
    
    # Docker 공식 GPG 키 추가
    curl -fsSL https://download.docker.com/linux/fedora/gpg | gpg --dearmor -o /usr/share/keyrings/docker-archive-keyring.gpg
    
    # Docker 저장소 추가
    echo "deb [arch=$(dpkg --print-architecture) signed-by=/usr/share/keyrings/docker-archive-keyring.gpg] https://download.docker.com/linux/fedora $(lsb_release -cs) stable" | tee /etc/apt/sources.list.d/docker.list > /dev/null
    
    # Amazon Linux 2023용 Docker 설치
    dnf config-manager --add-repo https://download.docker.com/linux/fedora/docker-ce.repo
    dnf install -y docker-ce docker-ce-cli containerd.io docker-compose-plugin
    
    # Docker 서비스 시작 및 자동 시작 설정
    systemctl start docker
    systemctl enable docker
    
    # ec2-user를 docker 그룹에 추가
    usermod -aG docker $USER
    
    # Docker 상태 확인
    if docker --version && docker-compose --version; then
        log_success "Docker 설치 완료"
    else
        error_exit "Docker 설치 실패"
    fi
}

# Docker Compose 설치 (최신 버전)
install_docker_compose() {
    log_info "Docker Compose 최신 버전 설치 중..."
    
    # 최신 버전 확인
    COMPOSE_VERSION=$(curl -s https://api.github.com/repos/docker/compose/releases/latest | grep 'tag_name' | cut -d'"' -f4)
    
    # Docker Compose 다운로드 및 설치
    curl -L "https://github.com/docker/compose/releases/download/$COMPOSE_VERSION/docker-compose-$(uname -s)-$(uname -m)" -o /usr/local/bin/docker-compose
    chmod +x /usr/local/bin/docker-compose
    
    # 심볼릭 링크 생성
    ln -sf /usr/local/bin/docker-compose /usr/bin/docker-compose
    
    # 설치 확인
    if docker-compose --version; then
        log_success "Docker Compose 설치 완료 (버전: $COMPOSE_VERSION)"
    else
        error_exit "Docker Compose 설치 실패"
    fi
}

# 프로젝트 디렉토리 설정
setup_project_directory() {
    log_info "프로젝트 디렉토리 설정 중..."
    
    # 프로젝트 디렉토리 생성
    mkdir -p $PROJECT_DIR
    mkdir -p $PROJECT_DIR/logs
    mkdir -p $PROJECT_DIR/data
    mkdir -p $PROJECT_DIR/backups
    mkdir -p $PROJECT_DIR/ssl
    mkdir -p /var/www/certbot
    
    # 권한 설정
    chown -R $USER:$USER $PROJECT_DIR
    chmod -R 755 $PROJECT_DIR
    
    log_success "프로젝트 디렉토리 설정 완료"
}

# Git 저장소 클론
clone_repository() {
    log_info "Git 저장소 클론 중..."
    
    # 기존 디렉토리가 있으면 백업
    if [ -d "$PROJECT_DIR/.git" ]; then
        log_warning "기존 Git 저장소 발견. 백업 중..."
        mv $PROJECT_DIR $PROJECT_DIR.backup.$(date +%Y%m%d_%H%M%S)
        mkdir -p $PROJECT_DIR
    fi
    
    # ec2-user로 전환하여 클론
    sudo -u $USER git clone $REPOSITORY_URL $PROJECT_DIR
    
    # 개발 브랜치로 변경
    cd $PROJECT_DIR
    sudo -u $USER git checkout develop
    
    log_success "Git 저장소 클론 완료"
}

# 환경 변수 파일 설정
setup_environment_file() {
    log_info "환경 변수 파일 설정 중..."
    
    cd $PROJECT_DIR
    
    # .env.example을 .env로 복사
    if [ -f ".env.example" ]; then
        sudo -u $USER cp .env.example .env
        
        # 기본값 설정 (실제 운영시에는 보안된 값으로 변경 필요)
        sudo -u $USER sed -i "s/ENVIRONMENT=dev/ENVIRONMENT=$ENVIRONMENT/" .env
        
        log_success "환경 변수 파일 생성 완료"
        log_warning "보안상 중요한 환경 변수들을 실제 값으로 변경해주세요:"
        echo "- JWT_SECRET"
        echo "- GOOGLE_CLIENT_ID"
        echo "- GOOGLE_CLIENT_SECRET"
        echo "- DB_PASSWORD"
        echo "- REDIS_PASSWORD"
        echo "- MINIO_SECRET_KEY"
    else
        log_warning ".env.example 파일이 없습니다. 수동으로 .env 파일을 생성해주세요."
    fi
}

# 방화벽 설정
setup_firewall() {
    log_info "방화벽 설정 중..."
    
    # firewalld 시작 및 활성화
    systemctl start firewalld
    systemctl enable firewalld
    
    # 필요한 포트 열기
    firewall-cmd --permanent --add-port=22/tcp    # SSH
    firewall-cmd --permanent --add-port=80/tcp    # HTTP
    firewall-cmd --permanent --add-port=443/tcp   # HTTPS
    firewall-cmd --permanent --add-port=8082/tcp  # Backend API (개발용)
    firewall-cmd --permanent --add-port=3000/tcp  # Frontend (개발용)
    firewall-cmd --permanent --add-port=8025/tcp  # MailHog (개발용)
    firewall-cmd --permanent --add-port=9001/tcp  # MinIO Console (개발용)
    firewall-cmd --permanent --add-port=3001/tcp  # Grafana (개발용)
    firewall-cmd --permanent --add-port=9090/tcp  # Prometheus (개발용)
    
    # 설정 적용
    firewall-cmd --reload
    
    log_success "방화벽 설정 완료"
}

# Fail2ban 설정
setup_fail2ban() {
    log_info "Fail2ban 보안 설정 중..."
    
    # Fail2ban 설정 파일 생성
    cat > /etc/fail2ban/jail.local << 'EOF'
[DEFAULT]
bantime = 3600
findtime = 600
maxretry = 3
backend = systemd

[sshd]
enabled = true
port = ssh
logpath = /var/log/secure
maxretry = 3
bantime = 3600

[nginx-http-auth]
enabled = true
port = http,https
logpath = /var/log/nginx/error.log
maxretry = 3
bantime = 3600

[nginx-noscript]
enabled = true
port = http,https
logpath = /var/log/nginx/access.log
maxretry = 6
bantime = 3600
EOF
    
    # Fail2ban 시작 및 활성화
    systemctl start fail2ban
    systemctl enable fail2ban
    
    log_success "Fail2ban 설정 완료"
}

# 스왑 파일 생성
setup_swap() {
    log_info "스왑 파일 설정 중..."
    
    # 기존 스왑 확인
    if swapon --show | grep -q "/swapfile"; then
        log_info "스왑 파일이 이미 존재합니다."
        return
    fi
    
    # 1GB 스왑 파일 생성
    dd if=/dev/zero of=/swapfile bs=1M count=1024
    chmod 600 /swapfile
    mkswap /swapfile
    swapon /swapfile
    
    # 부팅시 자동 마운트 설정
    echo '/swapfile swap swap defaults 0 0' >> /etc/fstab
    
    # 스왑 사용 정책 설정
    echo 'vm.swappiness=10' >> /etc/sysctl.conf
    sysctl vm.swappiness=10
    
    log_success "스왑 파일 설정 완료 (1GB)"
}

# CloudWatch Agent 설정
setup_cloudwatch() {
    log_info "CloudWatch Agent 설정 중..."
    
    # CloudWatch Agent 설정 파일 생성
    cat > /opt/aws/amazon-cloudwatch-agent/etc/amazon-cloudwatch-agent.json << 'EOF'
{
    "agent": {
        "metrics_collection_interval": 300,
        "run_as_user": "root"
    },
    "metrics": {
        "namespace": "WorkithMail/Dev",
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
                "measurement": ["io_time", "read_bytes", "write_bytes", "reads", "writes"],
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
            },
            "swap": {
                "measurement": ["swap_used_percent"],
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
                        "log_group_name": "/workith-mail/system",
                        "log_stream_name": "{instance_id}/messages"
                    },
                    {
                        "file_path": "/var/log/secure",
                        "log_group_name": "/workith-mail/security", 
                        "log_stream_name": "{instance_id}/secure"
                    },
                    {
                        "file_path": "/opt/workith-mail/logs/*.log",
                        "log_group_name": "/workith-mail/application",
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
    
    log_success "CloudWatch Agent 설정 완료"
}

# 시스템 최적화
optimize_system() {
    log_info "시스템 성능 최적화 중..."
    
    # 커널 매개변수 최적화
    cat >> /etc/sysctl.conf << 'EOF'

# Workith Mail 성능 최적화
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
fs.file-max=2097152
EOF
    
    # 설정 적용
    sysctl -p
    
    # 파일 디스크립터 제한 증가
    cat >> /etc/security/limits.conf << 'EOF'
* soft nofile 65535
* hard nofile 65535
* soft nproc 65535
* hard nproc 65535
EOF
    
    log_success "시스템 최적화 완료"
}

# Cron 작업 설정
setup_cron_jobs() {
    log_info "Cron 작업 설정 중..."
    
    # ec2-user의 crontab 설정
    sudo -u $USER crontab << 'EOF'
# Workith Mail 자동 관리 작업
# 5분마다 Docker 컨테이너 헬스체크
*/5 * * * * /opt/workith-mail/scripts/deployment/health-check.sh >> /opt/workith-mail/logs/health-check.log 2>&1

# 매일 자정 로그 정리
0 0 * * * find /opt/workith-mail/logs -name "*.log*" -mtime +7 -delete

# 매일 새벽 2시 데이터 백업
0 2 * * * /opt/workith-mail/scripts/deployment/deploy.sh backup >> /opt/workith-mail/logs/backup.log 2>&1

# 매주 일요일 새벽 3시 Docker 시스템 정리
0 3 * * 0 docker system prune -f --volumes >> /opt/workith-mail/logs/cleanup.log 2>&1

# SSL 인증서 자동 갱신 확인 (매일 정오)
0 12 * * * /opt/workith-mail/nginx/scripts/ssl-renew.sh >> /opt/workith-mail/logs/ssl-renew.log 2>&1
EOF
    
    # crontab 서비스 시작
    systemctl start crond
    systemctl enable crond
    
    log_success "Cron 작업 설정 완료"
}

# 로그 로테이션 설정
setup_log_rotation() {
    log_info "로그 로테이션 설정 중..."
    
    # Workith Mail 로그 로테이션 설정
    cat > /etc/logrotate.d/workith-mail << 'EOF'
/opt/workith-mail/logs/*.log {
    daily
    rotate 7
    compress
    delaycompress
    missingok
    notifempty
    copytruncate
    create 644 ec2-user ec2-user
}

/var/log/nginx/*.log {
    daily
    rotate 30
    compress
    delaycompress
    missingok
    notifempty
    sharedscripts
    postrotate
        if [ -f /var/run/nginx.pid ]; then
            kill -USR1 `cat /var/run/nginx.pid`
        fi
    endscript
}
EOF
    
    log_success "로그 로테이션 설정 완료"
}

# 스크립트 실행 권한 설정
setup_script_permissions() {
    log_info "스크립트 실행 권한 설정 중..."
    
    # 배포 스크립트들에 실행 권한 부여
    find $PROJECT_DIR/scripts -name "*.sh" -exec chmod +x {} \;
    find $PROJECT_DIR/nginx/scripts -name "*.sh" -exec chmod +x {} \;
    
    log_success "스크립트 권한 설정 완료"
}

# 완료 메시지 및 다음 단계 안내
show_completion_message() {
    log_success "=== Workith Mail 서버 설정 완료 ==="
    echo ""
    echo "다음 단계:"
    echo "1. 환경 변수 설정: vi $PROJECT_DIR/.env"
    echo "2. SSL 인증서 설정: $PROJECT_DIR/nginx/scripts/ssl-setup.sh"
    echo "3. 애플리케이션 배포: $PROJECT_DIR/scripts/deployment/deploy.sh"
    echo ""
    echo "유용한 명령어:"
    echo "- 서비스 상태 확인: $PROJECT_DIR/scripts/deployment/deploy.sh status"
    echo "- 로그 보기: $PROJECT_DIR/scripts/deployment/deploy.sh logs"
    echo "- 백업: $PROJECT_DIR/scripts/deployment/deploy.sh backup"
    echo ""
    echo "접속 정보:"
    echo "- SSH: ssh -i ~/.ssh/your-key.pem ec2-user@$(curl -s http://169.254.169.254/latest/meta-data/public-ipv4)"
    echo "- 애플리케이션: https://dev.workith.com (SSL 설정 후)"
    echo ""
    log_warning "보안을 위해 .env 파일의 기본 패스워드들을 변경해주세요!"
}

# 메인 실행 함수
main() {
    log_info "=== Workith Mail AWS EC2 서버 설정 시작 ==="
    
    check_root
    show_system_info
    
    install_packages
    install_docker
    install_docker_compose
    setup_project_directory
    clone_repository
    setup_environment_file
    setup_firewall
    setup_fail2ban
    setup_swap
    setup_cloudwatch
    optimize_system
    setup_cron_jobs
    setup_log_rotation
    setup_script_permissions
    
    show_completion_message
    
    log_success "서버 설정이 완료되었습니다!"
}

# 스크립트 실행
main "$@"