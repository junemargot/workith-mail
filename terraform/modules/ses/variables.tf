# SES 모듈 변수 정의

variable "project_name" {
  description = "프로젝트 이름"
  type        = string
}

variable "environment" {
  description = "환경 구분 (dev, staging, prod)"
  type        = string
}

variable "aws_region" {
  description = "AWS 리전"
  type        = string
  default     = "ap-northeast-2"
}

variable "domain_name" {
  description = "메일 도메인 이름"
  type        = string
}

variable "ses_from_email" {
  description = "SES 발신 이메일 주소"
  type        = string
}

variable "ses_test_emails" {
  description = "개발 환경에서 검증할 테스트 이메일 목록"
  type        = list(string)
  default     = []
}

variable "ses_bounce_email" {
  description = "반송 알림을 받을 이메일 주소"
  type        = string
  default     = ""
}

variable "ses_complaint_email" {
  description = "불만 제기 알림을 받을 이메일 주소"
  type        = string
  default     = ""
}

variable "tags" {
  description = "리소스 태그"
  type        = map(string)
  default     = {}
}