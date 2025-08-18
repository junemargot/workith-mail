# Workith Mail - AWS Dev Environment Terraform 구성
# 비용 최적화된 단일 EC2 인스턴스 기반 인프라

terraform {
  required_version = ">= 1.0"
  
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
  }
  
  # Terraform 상태 관리 (S3 백엔드 사용)
  backend "s3" {
    bucket         = "workith-terraform-state"
    key            = "dev/terraform.tfstate"
    region         = "ap-northeast-2"
    encrypt        = true
    # dynamodb_table = "workith-terraform-lock"  # DynamoDB 권한 부족으로 비활성화
  }
}

# AWS 프로바이더 설정
provider "aws" {
  region = var.aws_region
  
  default_tags {
    tags = {
      Environment = var.environment
      Project     = var.project_name
      ManagedBy   = "terraform"
      CostCenter  = "development"
    }
  }
}

# 현재 AWS 계정 정보 조회
data "aws_caller_identity" "current" {}

# 가용영역 정보 조회
data "aws_availability_zones" "available" {
  state = "available"
}

# Route53 호스팅 존 조회 (기존 도메인 사용)
data "aws_route53_zone" "main" {
  name = var.domain_name
}

# VPC 모듈 호출
module "vpc" {
  source = "./modules/vpc"
  
  project_name = var.project_name
  environment  = var.environment
  aws_region   = var.aws_region
  
  vpc_cidr             = var.vpc_cidr
  availability_zones   = data.aws_availability_zones.available.names
  public_subnet_cidrs  = var.public_subnet_cidrs
  private_subnet_cidrs = var.private_subnet_cidrs
}

# 보안 그룹 모듈 호출
module "security_groups" {
  source = "./modules/security"
  
  project_name = var.project_name
  environment  = var.environment
  vpc_id       = module.vpc.vpc_id
  
  # 개발자 IP 화이트리스트 (5명 팀원)
  allowed_ssh_cidrs = var.allowed_ssh_cidrs
}

# ECR 컨테이너 레지스트리 모듈 호출 - 밑에 이미 선언됨
# module "ecr" {
#   source = "./modules/ecr"
#
#   environment = var.environment
# }

# EC2 인스턴스 모듈 호출
module "ec2" {
  source = "./modules/ec2"
  
  project_name = var.project_name
  environment  = var.environment
  
  # 네트워크 설정
  vpc_id               = module.vpc.vpc_id
  public_subnet_id     = module.vpc.public_subnets[0]
  security_group_ids   = [
    module.security_groups.web_security_group_id,
    module.security_groups.ssh_security_group_id
  ]
  
  # EC2 설정
  instance_type = var.instance_type
  key_pair_name = var.key_pair_name
  aws_region    = var.aws_region
  
  # EBS 볼륨 설정 (비용 최적화)
  root_volume_size = var.root_volume_size
  root_volume_type = var.root_volume_type
  
  # 사용자 데이터 스크립트
  user_data = base64encode(templatefile("${path.module}/scripts/user-data.sh", {
    environment = var.environment
    project_name = var.project_name
  }))
}

# Route53 DNS 레코드 생성
resource "aws_route53_record" "dev" {
  zone_id = data.aws_route53_zone.main.zone_id
  name    = var.subdomain
  type    = "A"
  ttl     = 300
  records = [module.ec2.public_ip]
}

# Lambda 함수를 위한 IAM 역할
resource "aws_iam_role" "lambda_scheduler" {
  name = "${var.project_name}-${var.environment}-lambda-scheduler"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Action = "sts:AssumeRole"
        Effect = "Allow"
        Principal = {
          Service = "lambda.amazonaws.com"
        }
      }
    ]
  })
}

# Lambda 실행을 위한 IAM 정책
resource "aws_iam_role_policy" "lambda_scheduler_policy" {
  name = "${var.project_name}-${var.environment}-lambda-scheduler-policy"
  role = aws_iam_role.lambda_scheduler.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect = "Allow"
        Action = [
          "logs:CreateLogGroup",
          "logs:CreateLogStream",
          "logs:PutLogEvents"
        ]
        Resource = "arn:aws:logs:*:*:*"
      },
      {
        Effect = "Allow"
        Action = [
          "ec2:DescribeInstances",
          "ec2:StartInstances",
          "ec2:StopInstances"
        ]
        Resource = "*"
      }
    ]
  })
}

# CloudWatch 로그 그룹 (비용 최적화: 7일 보존)
resource "aws_cloudwatch_log_group" "lambda_logs" {
  name              = "/aws/lambda/${var.project_name}-${var.environment}-scheduler"
  retention_in_days = 7
}

# SES 이메일 서비스 모듈
module "ses" {
  source = "./modules/ses"

  project_name = var.project_name
  environment  = var.environment
  aws_region   = var.aws_region

  domain_name         = var.domain_name
  ses_from_email     = var.environment == "prod" ? "noreply@${var.domain_name}" : "dev@${var.domain_name}"
  ses_test_emails    = var.environment == "dev" ? ["test@workith.com", "admin@workith.com"] : []
  ses_bounce_email   = var.environment == "prod" ? "admin@${var.domain_name}" : ""
  ses_complaint_email = var.environment == "prod" ? "admin@${var.domain_name}" : ""

  tags = {
    Environment = var.environment
    Project     = var.project_name
    ManagedBy   = "terraform"
  }
}

# ECR (Elastic Container Registry) 모듈
module "ecr" {
  source = "./modules/ecr"
  
  project_name = var.project_name
  environment  = var.environment
  
  # 이미지 관리 설정
  image_tag_mutability    = "MUTABLE"
  scan_on_push           = true
  image_retention_count  = 10
  untagged_retention_days = 7
  
  # EC2 인스턴스와 현재 AWS 계정이 접근 가능하도록 설정
  allowed_principals = [
    "arn:aws:iam::${data.aws_caller_identity.current.account_id}:root",
    module.ec2.iam_role_arn
  ]
}

# Lambda 함수 모듈 호출
module "lambda_scheduler" {
  source = "./modules/lambda"
  
  project_name = var.project_name
  environment  = var.environment
  
  lambda_role_arn = aws_iam_role.lambda_scheduler.arn
  instance_id     = module.ec2.instance_id
  
  # 평일 09:00-19:00 스케줄 (한국 시간)
  start_schedule = "cron(0 0 * * MON-FRI)"  # UTC 00:00 = KST 09:00
  stop_schedule  = "cron(0 10 * * MON-FRI)" # UTC 10:00 = KST 19:00
}