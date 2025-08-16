# Workith Mail - Terraform 변수 정의
# AWS Dev 환경 구성을 위한 모든 설정 변수

# 기본 프로젝트 설정
variable "project_name" {
  description = "프로젝트 이름"
  type        = string
  default     = "workith-mail"
}

variable "environment" {
  description = "환경 구분 (dev, staging, prod)"
  type        = string
  default     = "dev"
}

variable "aws_region" {
  description = "AWS 리전"
  type        = string
  default     = "ap-northeast-2" # 서울 리전
}

# 네트워크 설정
variable "vpc_cidr" {
  description = "VPC CIDR 블록"
  type        = string
  default     = "10.0.0.0/16"
}

variable "public_subnet_cidrs" {
  description = "퍼블릭 서브넷 CIDR 리스트"
  type        = list(string)
  default     = ["10.0.1.0/24", "10.0.2.0/24"]
}

variable "private_subnet_cidrs" {
  description = "프라이빗 서브넷 CIDR 리스트"
  type        = list(string)
  default     = ["10.0.11.0/24", "10.0.12.0/24"]
}

# EC2 인스턴스 설정
variable "instance_type" {
  description = "EC2 인스턴스 타입 (비용 최적화: t4g.small)"
  type        = string
  default     = "t4g.small"
  
  validation {
    condition = contains([
      "t4g.nano", "t4g.micro", "t4g.small", "t4g.medium",
      "t3.nano", "t3.micro", "t3.small", "t3.medium"
    ], var.instance_type)
    error_message = "지원되는 인스턴스 타입을 선택해주세요."
  }
}

variable "key_pair_name" {
  description = "EC2 인스턴스 접근용 키 페어 이름"
  type        = string
  default     = "workith-mail-dev"
}

variable "root_volume_size" {
  description = "루트 EBS 볼륨 크기 (GB)"
  type        = number
  default     = 20
  
  validation {
    condition     = var.root_volume_size >= 8 && var.root_volume_size <= 100
    error_message = "볼륨 크기는 8GB 이상 100GB 이하여야 합니다."
  }
}

variable "root_volume_type" {
  description = "EBS 볼륨 타입 (비용 최적화: gp3)"
  type        = string
  default     = "gp3"
  
  validation {
    condition     = contains(["gp2", "gp3", "io1", "io2"], var.root_volume_type)
    error_message = "지원되는 EBS 볼륨 타입을 선택해주세요."
  }
}

# 보안 설정
variable "allowed_ssh_cidrs" {
  description = "SSH 접근 허용 IP 대역 (개발팀 5명)"
  type        = list(string)
  default = [
    "0.0.0.0/0"  # 임시 설정 - 실제 운영시 팀원 IP로 변경 필요
  ]
}

# 도메인 설정
variable "domain_name" {
  description = "메인 도메인 이름"
  type        = string
  default     = "workith.com"
}

variable "subdomain" {
  description = "개발 환경 서브도메인"
  type        = string
  default     = "dev"
}

# 애플리케이션 설정
variable "google_client_id" {
  description = "Google OAuth2 클라이언트 ID"
  type        = string
  sensitive   = true
}

variable "google_client_secret" {
  description = "Google OAuth2 클라이언트 시크릿"
  type        = string
  sensitive   = true
}

variable "jwt_secret" {
  description = "JWT 토큰 시크릿 키"
  type        = string
  sensitive   = true
}

variable "db_password" {
  description = "PostgreSQL 데이터베이스 비밀번호"
  type        = string
  sensitive   = true
  default     = "mail_secure_password_2024"
}

variable "redis_password" {
  description = "Redis 비밀번호"
  type        = string
  sensitive   = true
  default     = "redis_secure_password_2024"
}

variable "minio_access_key" {
  description = "MinIO 액세스 키"
  type        = string
  sensitive   = true
  default     = "workith_minio_admin"
}

variable "minio_secret_key" {
  description = "MinIO 시크릿 키"
  type        = string
  sensitive   = true
  default     = "workith_minio_secret_2024"
}

# 모니터링 설정
variable "grafana_password" {
  description = "Grafana 관리자 비밀번호"
  type        = string
  sensitive   = true
  default     = "grafana_admin_2024"
}

# 스케줄링 설정
variable "auto_shutdown_enabled" {
  description = "자동 셧다운 활성화 여부 (비용 절약)"
  type        = bool
  default     = true
}

variable "work_days" {
  description = "근무일 설정 (월-금)"
  type        = list(string)
  default     = ["MON", "TUE", "WED", "THU", "FRI"]
}

variable "work_start_hour_utc" {
  description = "근무 시작 시간 (UTC 기준) - KST 09:00"
  type        = number
  default     = 0
}

variable "work_end_hour_utc" {
  description = "근무 종료 시간 (UTC 기준) - KST 19:00"
  type        = number
  default     = 10
}

# 태그 설정
variable "additional_tags" {
  description = "추가 태그 설정"
  type        = map(string)
  default = {
    Team        = "Development"
    Owner       = "DevOps"
    CostCenter  = "Engineering"
    Backup      = "Daily"
    Monitoring  = "CloudWatch"
  }
}