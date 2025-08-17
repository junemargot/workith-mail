# EC2 모듈 - Workith Mail 서버 인스턴스
# 비용 최적화된 t4g.small 인스턴스 구성

# 최신 Amazon Linux 2023 ARM64 AMI 조회
data "aws_ami" "amazon_linux" {
  most_recent = true
  owners      = ["amazon"]

  filter {
    name   = "name"
    values = ["al2023-ami-*-arm64"]
  }

  filter {
    name   = "virtualization-type"
    values = ["hvm"]
  }

  filter {
    name   = "state"
    values = ["available"]
  }
}

# EC2 인스턴스 역할
resource "aws_iam_role" "ec2_role" {
  name = "${var.project_name}-${var.environment}-ec2-role"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Action = "sts:AssumeRole"
        Effect = "Allow"
        Principal = {
          Service = "ec2.amazonaws.com"
        }
      }
    ]
  })
}

# EC2 인스턴스 정책 (CloudWatch, SSM, S3 등)
resource "aws_iam_role_policy" "ec2_policy" {
  name = "${var.project_name}-${var.environment}-ec2-policy"
  role = aws_iam_role.ec2_role.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      # CloudWatch 로그 전송
      {
        Effect = "Allow"
        Action = [
          "logs:CreateLogGroup",
          "logs:CreateLogStream",
          "logs:PutLogEvents",
          "logs:DescribeLogStreams",
          "logs:DescribeLogGroups"
        ]
        Resource = "*"
      },
      # CloudWatch 메트릭 전송
      {
        Effect = "Allow"
        Action = [
          "cloudwatch:PutMetricData",
          "cloudwatch:GetMetricStatistics",
          "cloudwatch:ListMetrics"
        ]
        Resource = "*"
      },
      # SSM Session Manager 접근
      {
        Effect = "Allow"
        Action = [
          "ssm:UpdateInstanceInformation",
          "ssm:SendCommand",
          "ssm:ListCommands",
          "ssm:ListCommandInvocations",
          "ssm:DescribeInstanceInformation",
          "ssm:GetCommandInvocation",
          "ssm:StartSession",
          "ssm:TerminateSession"
        ]
        Resource = "*"
      },
      # ECR 접근 (Docker 이미지 pull/push)
      {
        Effect = "Allow"
        Action = [
          # 인증 및 기본 권한
          "ecr:GetAuthorizationToken",
          "ecr:DescribeRepositories",
          "ecr:ListImages",
          "ecr:DescribeImages",
          # Pull 권한
          "ecr:BatchCheckLayerAvailability",
          "ecr:GetDownloadUrlForLayer",
          "ecr:BatchGetImage",
          # Push 권한
          "ecr:InitiateLayerUpload",
          "ecr:UploadLayerPart",
          "ecr:CompleteLayerUpload",
          "ecr:PutImage",
          # 태그 관리
          "ecr:ListTagsForResource",
          "ecr:TagResource",
          "ecr:UntagResource"
        ]
        Resource = "*"
      },
      # AWS SES 이메일 발송 권한
      {
        Effect = "Allow"
        Action = [
          "ses:SendEmail",
          "ses:SendRawEmail",
          "ses:SendTemplatedEmail",
          "ses:SendBulkTemplatedEmail",
          "ses:GetSendQuota",
          "ses:GetSendStatistics",
          "ses:VerifyEmailIdentity",
          "ses:GetIdentityVerificationAttributes",
          "ses:ListIdentities",
          "ses:GetAccountSendingEnabled"
        ]
        Resource = "*"
      },
      # SES Configuration Set 관리
      {
        Effect = "Allow"
        Action = [
          "ses:PutConfigurationSetEventDestination",
          "ses:GetConfigurationSet",
          "ses:DescribeConfigurationSet"
        ]
        Resource = "arn:aws:ses:${var.aws_region}:*:configuration-set/workith-mail-*"
      }
    ]
  })
}

# EC2 인스턴스 프로파일
resource "aws_iam_instance_profile" "ec2_profile" {
  name = "${var.project_name}-${var.environment}-ec2-profile"
  role = aws_iam_role.ec2_role.name
}

# Elastic IP (고정 IP 주소)
resource "aws_eip" "main" {
  domain = "vpc"
  
  tags = {
    Name = "${var.project_name}-${var.environment}-eip"
  }

  lifecycle {
    prevent_destroy = true
  }
}

# EC2 인스턴스
resource "aws_instance" "main" {
  ami                     = data.aws_ami.amazon_linux.id
  instance_type           = var.instance_type
  key_name               = var.key_pair_name
  subnet_id              = var.public_subnet_id
  vpc_security_group_ids = var.security_group_ids
  iam_instance_profile   = aws_iam_instance_profile.ec2_profile.name

  # 사용자 데이터 스크립트 (초기 설정)
  user_data = var.user_data

  # 루트 볼륨 설정 (비용 최적화)
  root_block_device {
    volume_type           = var.root_volume_type
    volume_size           = var.root_volume_size
    encrypted             = true
    delete_on_termination = true

    tags = {
      Name = "${var.project_name}-${var.environment}-root-volume"
    }
  }

  # 메타데이터 설정 (보안 강화)
  metadata_options {
    http_endpoint               = "enabled"
    http_tokens                 = "required"
    http_put_response_hop_limit = 1
    instance_metadata_tags      = "enabled"
  }

  # 모니터링 활성화
  monitoring = true

  # 인스턴스 종료 방지
  disable_api_termination = false

  tags = {
    Name = "${var.project_name}-${var.environment}-server"
    Type = "WebServer"
    AutoShutdown = "true"
    WorkSchedule = "weekdays-only"
  }

  lifecycle {
    ignore_changes = [
      user_data,
      ami
    ]
  }
}

# Elastic IP를 인스턴스에 연결
resource "aws_eip_association" "main" {
  instance_id   = aws_instance.main.id
  allocation_id = aws_eip.main.id
}

# EBS 스냅샷 일일 백업을 위한 Data Lifecycle Manager - 권한 부족으로 비활성화
# resource "aws_dlm_lifecycle_policy" "ebs_backup" {
#   description        = "Daily EBS snapshot policy for ${var.project_name}-${var.environment}"
#   execution_role_arn = aws_iam_role.dlm_lifecycle_role.arn
#   state              = "ENABLED"
# 
#   policy_details {
#     resource_types   = ["VOLUME"]
#     target_tags = {
#       "Name" = "${var.project_name}-${var.environment}-root-volume"
#     }
# 
#     schedule {
#       name = "Daily snapshots"
# 
#       create_rule {
#         interval      = 24
#         interval_unit = "HOURS"
#         times         = ["03:00"]  # KST 12:00
#       }
# 
#       retain_rule {
#         count = 7  # 7일간 보존 (비용 최적화)
#       }
# 
#       copy_tags = true
# 
#       tags_to_add = {
#         SnapshotCreator = "DLM"
#         Environment     = var.environment
#       }
#     }
#   }
# }

# DLM을 위한 IAM 역할 - 권한 부족으로 비활성화
# resource "aws_iam_role" "dlm_lifecycle_role" {
#   name = "${var.project_name}-${var.environment}-dlm-lifecycle-role"
# 
#   assume_role_policy = jsonencode({
#     Version = "2012-10-17"
#     Statement = [
#       {
#         Action = "sts:AssumeRole"
#         Effect = "Allow"
#         Principal = {
#           Service = "dlm.amazonaws.com"
#         }
#       }
#     ]
#   })
# }

# DLM 정책 연결 - 권한 부족으로 비활성화
# resource "aws_iam_role_policy_attachment" "dlm_lifecycle_policy" {
#   role       = aws_iam_role.dlm_lifecycle_role.name
#   policy_arn = "arn:aws:iam::aws:policy/service-role/AWSDataLifecycleManagerServiceRole"
# }

# CloudWatch 알람 - CPU 사용률 모니터링
resource "aws_cloudwatch_metric_alarm" "high_cpu" {
  alarm_name          = "${var.project_name}-${var.environment}-high-cpu"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = "2"
  metric_name         = "CPUUtilization"
  namespace           = "AWS/EC2"
  period              = "300"
  statistic           = "Average"
  threshold           = "80"
  alarm_description   = "This metric monitors ec2 cpu utilization"
  alarm_actions       = []  # SNS 토픽 추가시 알림 설정

  dimensions = {
    InstanceId = aws_instance.main.id
  }

  tags = {
    Name = "${var.project_name}-${var.environment}-cpu-alarm"
  }
}

# CloudWatch 알람 - 메모리 사용률 모니터링 (CloudWatch Agent 필요)
resource "aws_cloudwatch_metric_alarm" "high_memory" {
  alarm_name          = "${var.project_name}-${var.environment}-high-memory"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = "2"
  metric_name         = "MemoryUtilization"
  namespace           = "CWAgent"
  period              = "300"
  statistic           = "Average"
  threshold           = "85"
  alarm_description   = "This metric monitors ec2 memory utilization"
  alarm_actions       = []

  dimensions = {
    InstanceId = aws_instance.main.id
  }

  tags = {
    Name = "${var.project_name}-${var.environment}-memory-alarm"
  }
}

# CloudWatch 알람 - 디스크 사용률 모니터링
resource "aws_cloudwatch_metric_alarm" "high_disk" {
  alarm_name          = "${var.project_name}-${var.environment}-high-disk"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = "2"
  metric_name         = "DiskSpaceUtilization"
  namespace           = "CWAgent"
  period              = "300"
  statistic           = "Average"
  threshold           = "85"
  alarm_description   = "This metric monitors ec2 disk utilization"
  alarm_actions       = []

  dimensions = {
    InstanceId   = aws_instance.main.id
    MountPath    = "/"
    Filesystem   = "/dev/nvme0n1p1"
  }

  tags = {
    Name = "${var.project_name}-${var.environment}-disk-alarm"
  }
}