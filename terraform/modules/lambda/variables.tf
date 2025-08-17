# Lambda 모듈 변수 정의

variable "project_name" {
  description = "프로젝트 이름"
  type        = string
}

variable "environment" {
  description = "환경 구분"
  type        = string
}

variable "lambda_role_arn" {
  description = "Lambda 실행을 위한 IAM 역할 ARN"
  type        = string
}

variable "instance_id" {
  description = "제어할 EC2 인스턴스 ID"
  type        = string
}

variable "start_schedule" {
  description = "인스턴스 시작 스케줄 (cron 표현식)"
  type        = string
  default     = "cron(0 0 ? * 2-6 *)"  # 평일 09:00 KST (월-금 = 2-6)
}

variable "stop_schedule" {
  description = "인스턴스 중지 스케줄 (cron 표현식)"
  type        = string
  default     = "cron(0 10 ? * 2-6 *)" # 평일 19:00 KST (월-금 = 2-6)
}

variable "notification_emails" {
  description = "알림 받을 이메일 주소 리스트"
  type        = list(string)
  default     = []
}