# AWS SES 모듈 - 이메일 서비스 설정
# 포트 25 제한을 우회하기 위한 SES 구성

# 도메인 검증 (운영 환경)
resource "aws_ses_domain_identity" "main" {
  count  = var.environment == "prod" ? 1 : 0
  domain = var.domain_name
}

# 도메인 DKIM 설정 (운영 환경)
resource "aws_ses_domain_dkim" "main" {
  count  = var.environment == "prod" ? 1 : 0
  domain = aws_ses_domain_identity.main[0].domain
}

# 이메일 주소 검증 (개발 환경)
resource "aws_ses_email_identity" "from_email" {
  count = var.environment == "dev" ? 1 : 0
  email = var.ses_from_email
}

# 테스트용 이메일 주소 검증 (개발 환경)
resource "aws_ses_email_identity" "test_emails" {
  for_each = var.environment == "dev" ? toset(var.ses_test_emails) : toset([])
  email    = each.value
}

# Configuration Set - 개발 환경
resource "aws_ses_configuration_set" "dev" {
  count = var.environment == "dev" ? 1 : 0
  name  = "workith-mail-dev"

  # sending_enabled는 aws_ses_configuration_set 리소스에서 지원되지 않음
}

# Configuration Set - 운영 환경
resource "aws_ses_configuration_set" "prod" {
  count = var.environment == "prod" ? 1 : 0
  name  = "workith-mail-prod"

  # sending_enabled는 aws_ses_configuration_set 리소스에서 지원되지 않음
}

# CloudWatch 이벤트 대상 설정 (메트릭 수집) - SESv2 API 사용
resource "aws_sesv2_configuration_set_event_destination" "cloudwatch" {
  configuration_set_name = var.environment == "prod" ? aws_ses_configuration_set.prod[0].name : aws_ses_configuration_set.dev[0].name
  event_destination_name = "${var.project_name}-${var.environment}-ses-events"

  event_destination {
    enabled = true
    
    cloud_watch_destination {
      dimension_configuration {
        default_dimension_value = "default"
        dimension_name         = "MessageTag"
        dimension_value_source = "MESSAGE_TAG"
      }
    }
    
    matching_event_types = [
      "SEND",
      "BOUNCE",
      "COMPLAINT",
      "DELIVERY",
      "REJECT"
    ]
  }
}

# SNS 토픽 - 반송 알림 - 권한 부족으로 비활성화
# resource "aws_sns_topic" "ses_bounce" {
#   name = "${var.project_name}-${var.environment}-ses-bounce"
#   
#   tags = merge(
#     var.tags,
#     {
#       Purpose = "SES Bounce Notifications"
#     }
#   )
# }

# SNS 토픽 - 불만 제기 알림 - 권한 부족으로 비활성화
# resource "aws_sns_topic" "ses_complaint" {
#   name = "${var.project_name}-${var.environment}-ses-complaint"
#   
#   tags = merge(
#     var.tags,
#     {
#       Purpose = "SES Complaint Notifications"
#     }
#   )
# }

# SNS 이메일 구독 - 반송 알림 - 권한 부족으로 비활성화
# resource "aws_sns_topic_subscription" "ses_bounce_email" {
#   count     = var.ses_bounce_email != "" ? 1 : 0
#   topic_arn = aws_sns_topic.ses_bounce.arn
#   protocol  = "email"
#   endpoint  = var.ses_bounce_email
# }

# SNS 이메일 구독 - 불만 제기 알림 - 권한 부족으로 비활성화
# resource "aws_sns_topic_subscription" "ses_complaint_email" {
#   count     = var.ses_complaint_email != "" ? 1 : 0
#   topic_arn = aws_sns_topic.ses_complaint.arn
#   protocol  = "email"
#   endpoint  = var.ses_complaint_email
# }

# 반송 알림 설정 - 권한 부족으로 비활성화
# resource "aws_ses_identity_notification_topic" "bounce" {
#   count                    = var.environment == "prod" ? 1 : 0
#   topic_arn               = aws_sns_topic.ses_bounce.arn
#   notification_type       = "Bounce"
#   identity                = aws_ses_domain_identity.main[0].domain
#   include_original_headers = true
# }

# 불만 제기 알림 설정 - 권한 부족으로 비활성화
# resource "aws_ses_identity_notification_topic" "complaint" {
#   count                    = var.environment == "prod" ? 1 : 0
#   topic_arn               = aws_sns_topic.ses_complaint.arn
#   notification_type       = "Complaint"
#   identity                = aws_ses_domain_identity.main[0].domain
#   include_original_headers = true
# }

# CloudWatch 알람 - 높은 반송률
resource "aws_cloudwatch_metric_alarm" "ses_bounce_rate" {
  alarm_name          = "${var.project_name}-${var.environment}-ses-high-bounce-rate"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = "2"
  metric_name        = "Reputation.BounceRate"
  namespace          = "AWS/SES"
  period             = "900"
  statistic          = "Average"
  threshold          = "0.05"
  alarm_description  = "This metric monitors SES bounce rate"
  # alarm_actions      = [aws_sns_topic.ses_bounce.arn]

  tags = merge(
    var.tags,
    {
      Purpose = "SES Monitoring"
    }
  )
}

# CloudWatch 알람 - 높은 불만 제기율
resource "aws_cloudwatch_metric_alarm" "ses_complaint_rate" {
  alarm_name          = "${var.project_name}-${var.environment}-ses-high-complaint-rate"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = "2"
  metric_name        = "Reputation.ComplaintRate"
  namespace          = "AWS/SES"
  period             = "900"
  statistic          = "Average"
  threshold          = "0.001"
  alarm_description  = "This metric monitors SES complaint rate"
  # alarm_actions      = [aws_sns_topic.ses_complaint.arn]

  tags = merge(
    var.tags,
    {
      Purpose = "SES Monitoring"
    }
  )
}

# SES 발송 정책 (운영 환경에서 특정 도메인으로만 발송 제한)
resource "aws_ses_identity_policy" "main" {
  count    = var.environment == "prod" ? 1 : 0
  identity = aws_ses_domain_identity.main[0].arn
  name     = "${var.project_name}-${var.environment}-ses-policy"

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect = "Allow"
        Principal = {
          AWS = "arn:aws:iam::${data.aws_caller_identity.current.account_id}:root"
        }
        Action = [
          "ses:SendEmail",
          "ses:SendRawEmail"
        ]
        Resource = aws_ses_domain_identity.main[0].arn
        Condition = {
          StringEquals = {
            "ses:FromAddress" = [
              "noreply@${var.domain_name}",
              "support@${var.domain_name}",
              "admin@${var.domain_name}"
            ]
          }
        }
      }
    ]
  })
}

# 현재 AWS 계정 정보
data "aws_caller_identity" "current" {}