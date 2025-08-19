# Workith Mail - Terraform 출력 정의
# 배포 완료 후 필요한 정보들을 출력

# 인프라 기본 정보
output "vpc_id" {
  description = "생성된 VPC ID"
  value       = module.vpc.vpc_id
}

output "vpc_cidr" {
  description = "VPC CIDR 블록"
  value       = module.vpc.vpc_cidr
}

output "public_subnet_ids" {
  description = "퍼블릭 서브넷 ID 리스트"
  value       = module.vpc.public_subnets
}

output "private_subnet_ids" {
  description = "프라이빗 서브넷 ID 리스트"
  value       = module.vpc.private_subnets
}

# EC2 인스턴스 정보
output "instance_id" {
  description = "EC2 인스턴스 ID"
  value       = module.ec2.instance_id
}

output "instance_public_ip" {
  description = "EC2 인스턴스 퍼블릭 IP"
  value       = module.ec2.public_ip
}

output "instance_private_ip" {
  description = "EC2 인스턴스 프라이빗 IP"
  value       = module.ec2.private_ip
}

output "instance_public_dns" {
  description = "EC2 인스턴스 퍼블릭 DNS"
  value       = module.ec2.public_dns
}

# 보안 그룹 정보
output "web_security_group_id" {
  description = "웹 서비스용 보안 그룹 ID"
  value       = module.security_groups.web_security_group_id
}

output "ssh_security_group_id" {
  description = "SSH 접근용 보안 그룹 ID"
  value       = module.security_groups.ssh_security_group_id
}

# ECR 레지스트리 정보
output "ecr_backend_repository_url" {
  description = "Backend ECR 저장소 URL"
  value       = module.ecr.backend_repository_url
}

output "ecr_frontend_repository_url" {
  description = "Frontend ECR 저장소 URL"
  value       = module.ecr.frontend_repository_url
}

output "ecr_registry_id" {
  description = "ECR 레지스트리 ID"
  value       = module.ecr.registry_id
}

# DNS 정보
output "application_url" {
  description = "애플리케이션 접근 URL"
  value       = "https://${var.subdomain}.${var.domain_name}"
}

output "route53_record_fqdn" {
  description = "Route53 레코드 FQDN"
  value       = aws_route53_record.dev.fqdn
}

# 배포 가이드 정보
output "ssh_connection_command" {
  description = "SSH 접속 명령어"
  value       = "ssh -i ~/.ssh/${var.key_pair_name}.pem ec2-user@${module.ec2.public_ip}"
}

output "docker_commands" {
  description = "Docker 배포 명령어 가이드"
  value = {
    clone_repository = "git clone https://github.com/workith/workith-mail.git"
    navigate_to_dir  = "cd workith-mail"
    start_services   = "docker-compose -f docker-compose.aws-dev.yml up -d"
    check_status     = "docker-compose -f docker-compose.aws-dev.yml ps"
    view_logs        = "docker-compose -f docker-compose.aws-dev.yml logs -f"
    stop_services    = "docker-compose -f docker-compose.aws-dev.yml down"
  }
}

# 환경 변수 설정 가이드
output "environment_variables" {
  description = "필수 환경 변수 설정 가이드"
  value = {
    instruction = "다음 환경 변수들을 .env 파일에 설정해주세요:"
    variables = [
      "GOOGLE_CLIENT_ID=${var.google_client_id}",
      "GOOGLE_CLIENT_SECRET=<sensitive>",
      "JWT_SECRET=<sensitive>",
      "DB_PASSWORD=${var.db_password}",
      "REDIS_PASSWORD=${var.redis_password}",
      "MINIO_ACCESS_KEY=${var.minio_access_key}",
      "MINIO_SECRET_KEY=<sensitive>",
      "GRAFANA_PASSWORD=<sensitive>"
    ]
  }
  sensitive = true
}

# 모니터링 접근 정보
output "monitoring_urls" {
  description = "모니터링 도구 접근 URL"
  value = {
    application     = "https://${var.subdomain}.${var.domain_name}"
    swagger_ui      = "https://${var.subdomain}.${var.domain_name}/swagger-ui.html"
    health_check    = "https://${var.subdomain}.${var.domain_name}/actuator/health"
    mailhog         = "http://${module.ec2.public_ip}:8025"
    minio_console   = "http://${module.ec2.public_ip}:9001"
    prometheus      = "http://${module.ec2.public_ip}:9090"
    grafana         = "http://${module.ec2.public_ip}:3001"
  }
}

# 비용 최적화 정보
output "cost_optimization_info" {
  description = "비용 최적화 정보"
  value = {
    instance_type     = var.instance_type
    auto_shutdown     = var.auto_shutdown_enabled
    work_schedule     = "평일 ${var.work_start_hour_utc + 9}:00 - ${var.work_end_hour_utc + 9}:00 (KST)"
    estimated_cost    = "월 약 $12-15 (평일만 운영시)"
    storage_type      = var.root_volume_type
    storage_size      = "${var.root_volume_size}GB"
  }
}

# Lambda 스케줄러 정보
output "lambda_scheduler_info" {
  description = "Lambda 스케줄러 정보"
  value = {
    function_name = module.lambda_scheduler.function_name
    start_schedule = "평일 09:00 (KST) - 인스턴스 시작"
    stop_schedule  = "평일 19:00 (KST) - 인스턴스 중지"
    log_group     = aws_cloudwatch_log_group.lambda_logs.name
  }
}

# 보안 설정 정보
output "security_configuration" {
  description = "보안 설정 정보"
  value = {
    allowed_ssh_cidrs = var.allowed_ssh_cidrs
    key_pair_name     = var.key_pair_name
    encryption_at_rest = "EBS 볼륨 암호화 활성화됨"
    ssl_certificate   = "Let's Encrypt 자동 갱신 설정"
  }
}

# ECR 리포지토리 정보
output "ecr_repositories" {
  description = "ECR 리포지토리 URL"
  value = {
    backend  = module.ecr.backend_repository_url
    frontend = module.ecr.frontend_repository_url
  }
}

output "ecr_login_command" {
  description = "ECR 로그인 명령어"
  value       = "aws ecr get-login-password --region ${var.aws_region} | docker login --username AWS --password-stdin ${data.aws_caller_identity.current.account_id}.dkr.ecr.${var.aws_region}.amazonaws.com"
}

# SES 이메일 서비스 정보
output "ses_configuration" {
  description = "AWS SES 설정 정보"
  value = {
    configuration_set = module.ses.configuration_set_name
    from_email       = module.ses.from_email
    # bounce_topic     = module.ses.bounce_topic_arn
    # complaint_topic  = module.ses.complaint_topic_arn
    mode            = var.environment == "prod" ? "Production" : "Sandbox"
    daily_limit     = var.environment == "prod" ? "50,000" : "200"
    per_second_rate = var.environment == "prod" ? "50" : "14"
  }
}

output "ses_dns_records" {
  description = "DNS에 추가해야 할 SES 관련 레코드"
  value       = module.ses.dns_records_to_add
}

# 백업 및 복구 정보
output "backup_information" {
  description = "백업 및 복구 정보"
  value = {
    ebs_snapshots = "일일 자동 스냅샷 (7일 보존)"
    docker_volumes = "Docker 볼륨 별도 백업 권장"
    database_backup = "PostgreSQL 덤프 일일 백업 권장"
    configuration_backup = "Git 리포지토리에 설정 파일 보관"
  }
}