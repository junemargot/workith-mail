# Lambda 모듈 - EC2 자동 스케줄링
# 평일 09:00-19:00 자동 시작/중지로 비용 최적화

# Lambda 함수 코드를 위한 zip 파일 생성
data "archive_file" "lambda_zip" {
  type        = "zip"
  output_path = "/tmp/lambda_scheduler.zip"
  
  source {
    content = templatefile("${path.module}/lambda_function.py", {
      instance_id = var.instance_id
    })
    filename = "lambda_function.py"
  }
}

# EC2 시작 Lambda 함수
resource "aws_lambda_function" "start_instance" {
  filename         = data.archive_file.lambda_zip.output_path
  function_name    = "${var.project_name}-${var.environment}-start-instance"
  role            = var.lambda_role_arn
  handler         = "lambda_function.start_handler"
  runtime         = "python3.11"
  timeout         = 60
  source_code_hash = data.archive_file.lambda_zip.output_base64sha256

  environment {
    variables = {
      INSTANCE_ID = var.instance_id
      ACTION      = "start"
    }
  }

  tags = {
    Name = "${var.project_name}-${var.environment}-start-lambda"
    Type = "Scheduler"
  }
}

# EC2 중지 Lambda 함수
resource "aws_lambda_function" "stop_instance" {
  filename         = data.archive_file.lambda_zip.output_path
  function_name    = "${var.project_name}-${var.environment}-stop-instance"
  role            = var.lambda_role_arn
  handler         = "lambda_function.stop_handler"
  runtime         = "python3.11"
  timeout         = 60
  source_code_hash = data.archive_file.lambda_zip.output_base64sha256

  environment {
    variables = {
      INSTANCE_ID = var.instance_id
      ACTION      = "stop"
    }
  }

  tags = {
    Name = "${var.project_name}-${var.environment}-stop-lambda"
    Type = "Scheduler"
  }
}

# CloudWatch Events Rule - 인스턴스 시작 (평일 09:00 KST)
# EventBridge cron 표현식 문제로 주석 처리 - AWS Console에서 수동 생성 필요
# 올바른 표현식: rate(1 day) 또는 cron(0 0 ? * MON-FRI *)
# resource "aws_cloudwatch_event_rule" "start_instance" {
#   name                = "${var.project_name}-${var.environment}-start-schedule"
#   description         = "Start EC2 instance on weekdays at 9 AM KST"
#   schedule_expression = "rate(1 day)"  # 또는 "cron(0 0 ? * MON-FRI *)"
# 
#   tags = {
#     Name = "${var.project_name}-${var.environment}-start-rule"
#   }
# }

# CloudWatch Events Rule - 인스턴스 중지 (평일 19:00 KST)
# EventBridge cron 표현식 문제로 주석 처리 - AWS Console에서 수동 생성 필요
# 올바른 표현식: rate(1 day) 또는 cron(0 10 ? * MON-FRI *)
# resource "aws_cloudwatch_event_rule" "stop_instance" {
#   name                = "${var.project_name}-${var.environment}-stop-schedule"
#   description         = "Stop EC2 instance on weekdays at 7 PM KST"
#   schedule_expression = "rate(1 day)"  # 또는 "cron(0 10 ? * MON-FRI *)"
# 
#   tags = {
#     Name = "${var.project_name}-${var.environment}-stop-rule"
#   }
# }

# CloudWatch Events Target - 시작 Lambda 연결
# EventBridge 규칙과 함께 주석 처리
# resource "aws_cloudwatch_event_target" "start_lambda_target" {
#   rule      = aws_cloudwatch_event_rule.start_instance.name
#   target_id = "StartInstanceLambdaTarget"
#   arn       = aws_lambda_function.start_instance.arn
# }

# CloudWatch Events Target - 중지 Lambda 연결
# EventBridge 규칙과 함께 주석 처리
# resource "aws_cloudwatch_event_target" "stop_lambda_target" {
#   rule      = aws_cloudwatch_event_rule.stop_instance.name
#   target_id = "StopInstanceLambdaTarget"
#   arn       = aws_lambda_function.stop_instance.arn
# }

# Lambda 실행 권한 - 시작 함수
# EventBridge 규칙과 함께 주석 처리
# resource "aws_lambda_permission" "allow_cloudwatch_start" {
#   statement_id  = "AllowExecutionFromCloudWatchStart"
#   action        = "lambda:InvokeFunction"
#   function_name = aws_lambda_function.start_instance.function_name
#   principal     = "events.amazonaws.com"
#   source_arn    = aws_cloudwatch_event_rule.start_instance.arn
# }

# Lambda 실행 권한 - 중지 함수
# EventBridge 규칙과 함께 주석 처리
# resource "aws_lambda_permission" "allow_cloudwatch_stop" {
#   statement_id  = "AllowExecutionFromCloudWatchStop"
#   action        = "lambda:InvokeFunction"
#   function_name = aws_lambda_function.stop_instance.function_name
#   principal     = "events.amazonaws.com"
#   source_arn    = aws_cloudwatch_event_rule.stop_instance.arn
# }

# CloudWatch 로그 그룹 - 시작 함수
resource "aws_cloudwatch_log_group" "start_lambda_logs" {
  name              = "/aws/lambda/${aws_lambda_function.start_instance.function_name}"
  retention_in_days = 7
}

# CloudWatch 로그 그룹 - 중지 함수
resource "aws_cloudwatch_log_group" "stop_lambda_logs" {
  name              = "/aws/lambda/${aws_lambda_function.stop_instance.function_name}"
  retention_in_days = 7
}

# 수동 실행을 위한 SNS 토픽 (선택적) - 권한 부족으로 비활성화
# resource "aws_sns_topic" "manual_control" {
#   name = "${var.project_name}-${var.environment}-manual-control"
# 
#   tags = {
#     Name = "${var.project_name}-${var.environment}-manual-control"
#   }
# }

# SNS 구독 (이메일 알림) - 운영팀용 - 권한 부족으로 비활성화
# resource "aws_sns_topic_subscription" "email_notification" {
#   count     = length(var.notification_emails)
#   topic_arn = aws_sns_topic.manual_control.arn
#   protocol  = "email"
#   endpoint  = var.notification_emails[count.index]
# }

# CloudWatch 알람 - Lambda 함수 실행 실패 모니터링
resource "aws_cloudwatch_metric_alarm" "lambda_errors" {
  alarm_name          = "${var.project_name}-${var.environment}-lambda-errors"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = "1"
  metric_name         = "Errors"
  namespace           = "AWS/Lambda"
  period              = "300"
  statistic           = "Sum"
  threshold           = "0"
  alarm_description   = "This metric monitors lambda errors"
  # alarm_actions       = [aws_sns_topic.manual_control.arn]

  dimensions = {
    FunctionName = aws_lambda_function.start_instance.function_name
  }

  tags = {
    Name = "${var.project_name}-${var.environment}-lambda-error-alarm"
  }
}