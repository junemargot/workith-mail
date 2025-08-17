# Lambda 모듈 출력 정의

output "start_function_name" {
  description = "시작 Lambda 함수 이름"
  value       = aws_lambda_function.start_instance.function_name
}

output "stop_function_name" {
  description = "중지 Lambda 함수 이름"
  value       = aws_lambda_function.stop_instance.function_name
}

output "start_function_arn" {
  description = "시작 Lambda 함수 ARN"
  value       = aws_lambda_function.start_instance.arn
}

output "stop_function_arn" {
  description = "중지 Lambda 함수 ARN"
  value       = aws_lambda_function.stop_instance.arn
}

output "function_name" {
  description = "Lambda 함수 기본 이름 (호환성)"
  value       = aws_lambda_function.start_instance.function_name
}

# EventBridge 규칙 관련 출력 - 현재 비활성화
# output "start_schedule_rule" {
#   description = "시작 스케줄 규칙 이름"
#   value       = aws_cloudwatch_event_rule.start_instance.name
# }
# 
# output "stop_schedule_rule" {
#   description = "중지 스케줄 규칙 이름"
#   value       = aws_cloudwatch_event_rule.stop_instance.name
# }

# output "sns_topic_arn" {
#   description = "수동 제어용 SNS 토픽 ARN"
#   value       = aws_sns_topic.manual_control.arn
# }