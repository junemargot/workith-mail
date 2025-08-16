# 보안 그룹 모듈 - Workith Mail 보안 설정
# 최소 권한 원칙에 따른 보안 그룹 구성

# 웹 서비스용 보안 그룹 (HTTP/HTTPS)
resource "aws_security_group" "web" {
  name_prefix = "${var.project_name}-${var.environment}-web-"
  description = "Web security group for Workith Mail"
  vpc_id      = var.vpc_id

  # HTTP 인바운드 (Let's Encrypt 인증서 갱신용)
  ingress {
    description = "HTTP from anywhere"
    from_port   = 80
    to_port     = 80
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  # HTTPS 인바운드
  ingress {
    description = "HTTPS from anywhere"
    from_port   = 443
    to_port     = 443
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  # 개발 환경용 포트들 (프로덕션에서는 제거)
  ingress {
    description = "Backend API"
    from_port   = 8082
    to_port     = 8082
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  ingress {
    description = "Frontend Dev Server"
    from_port   = 3000
    to_port     = 3000
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  # MailHog 웹 UI (개발 환경용)
  ingress {
    description = "MailHog Web UI"
    from_port   = 8025
    to_port     = 8025
    protocol    = "tcp"
    cidr_blocks = var.allowed_ssh_cidrs
  }

  # MinIO Console (개발 환경용)
  ingress {
    description = "MinIO Console"
    from_port   = 9001
    to_port     = 9001
    protocol    = "tcp"
    cidr_blocks = var.allowed_ssh_cidrs
  }

  # Prometheus (모니터링)
  ingress {
    description = "Prometheus"
    from_port   = 9090
    to_port     = 9090
    protocol    = "tcp"
    cidr_blocks = var.allowed_ssh_cidrs
  }

  # Grafana (모니터링)
  ingress {
    description = "Grafana"
    from_port   = 3001
    to_port     = 3001
    protocol    = "tcp"
    cidr_blocks = var.allowed_ssh_cidrs
  }

  # 모든 아웃바운드 허용
  egress {
    description = "All outbound traffic"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = {
    Name = "${var.project_name}-${var.environment}-web-sg"
    Type = "WebSecurity"
  }

  lifecycle {
    create_before_destroy = true
  }
}

# SSH 접근용 보안 그룹
resource "aws_security_group" "ssh" {
  name_prefix = "${var.project_name}-${var.environment}-ssh-"
  description = "SSH security group for Workith Mail"
  vpc_id      = var.vpc_id

  # SSH 인바운드 (개발팀 IP만 허용)
  ingress {
    description = "SSH from development team"
    from_port   = 22
    to_port     = 22
    protocol    = "tcp"
    cidr_blocks = var.allowed_ssh_cidrs
  }

  # 모든 아웃바운드 허용
  egress {
    description = "All outbound traffic"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = {
    Name = "${var.project_name}-${var.environment}-ssh-sg"
    Type = "SSHSecurity"
  }

  lifecycle {
    create_before_destroy = true
  }
}

# 데이터베이스용 보안 그룹 (내부 통신용)
resource "aws_security_group" "database" {
  name_prefix = "${var.project_name}-${var.environment}-db-"
  description = "Database security group for Workith Mail"
  vpc_id      = var.vpc_id

  # PostgreSQL (VPC 내부에서만 접근)
  ingress {
    description     = "PostgreSQL from web servers"
    from_port       = 5432
    to_port         = 5432
    protocol        = "tcp"
    security_groups = [aws_security_group.web.id]
  }

  # Redis (VPC 내부에서만 접근)
  ingress {
    description     = "Redis from web servers"
    from_port       = 6379
    to_port         = 6379
    protocol        = "tcp"
    security_groups = [aws_security_group.web.id]
  }

  # MinIO API (VPC 내부에서만 접근)
  ingress {
    description     = "MinIO API from web servers"
    from_port       = 9000
    to_port         = 9000
    protocol        = "tcp"
    security_groups = [aws_security_group.web.id]
  }

  # 모든 아웃바운드 허용
  egress {
    description = "All outbound traffic"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = {
    Name = "${var.project_name}-${var.environment}-db-sg"
    Type = "DatabaseSecurity"
  }

  lifecycle {
    create_before_destroy = true
  }
}

# ALB용 보안 그룹 (향후 로드밸런서 추가시 사용)
resource "aws_security_group" "alb" {
  name_prefix = "${var.project_name}-${var.environment}-alb-"
  description = "ALB security group for Workith Mail"
  vpc_id      = var.vpc_id

  # HTTP 인바운드
  ingress {
    description = "HTTP from anywhere"
    from_port   = 80
    to_port     = 80
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  # HTTPS 인바운드
  ingress {
    description = "HTTPS from anywhere"
    from_port   = 443
    to_port     = 443
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  # 백엔드로 아웃바운드
  egress {
    description     = "Backend API"
    from_port       = 8082
    to_port         = 8082
    protocol        = "tcp"
    security_groups = [aws_security_group.web.id]
  }

  # 프론트엔드로 아웃바운드
  egress {
    description     = "Frontend"
    from_port       = 3000
    to_port         = 3000
    protocol        = "tcp"
    security_groups = [aws_security_group.web.id]
  }

  tags = {
    Name = "${var.project_name}-${var.environment}-alb-sg"
    Type = "LoadBalancerSecurity"
  }

  lifecycle {
    create_before_destroy = true
  }
}