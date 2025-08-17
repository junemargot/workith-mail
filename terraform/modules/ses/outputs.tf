# SES 모듈 출력 값

output "domain_identity_arn" {
  description = "SES 도메인 아이덴티티 ARN"
  value       = var.environment == "prod" ? aws_ses_domain_identity.main[0].arn : null
}

output "domain_verification_token" {
  description = "도메인 검증 토큰"
  value       = var.environment == "prod" ? aws_ses_domain_identity.main[0].verification_token : null
}

output "dkim_tokens" {
  description = "DKIM 토큰 목록 (DNS CNAME 레코드용)"
  value       = var.environment == "prod" ? aws_ses_domain_dkim.main[0].dkim_tokens : []
}

output "configuration_set_name" {
  description = "SES Configuration Set 이름"
  value       = var.environment == "prod" ? aws_ses_configuration_set.prod[0].name : aws_ses_configuration_set.dev[0].name
}

# output "bounce_topic_arn" {
#   description = "반송 알림 SNS 토픽 ARN"
#   value       = aws_sns_topic.ses_bounce.arn
# }
# 
# output "complaint_topic_arn" {
#   description = "불만 제기 알림 SNS 토픽 ARN"
#   value       = aws_sns_topic.ses_complaint.arn
# }

output "from_email" {
  description = "발신 이메일 주소"
  value       = var.ses_from_email
}

output "dns_records_to_add" {
  description = "DNS에 추가해야 할 레코드 정보"
  value = var.environment == "prod" ? {
    txt_verification = {
      type  = "TXT"
      name  = "_amazonses.${var.domain_name}"
      value = aws_ses_domain_identity.main[0].verification_token
    }
    dkim_records = [
      for token in aws_ses_domain_dkim.main[0].dkim_tokens : {
        type  = "CNAME"
        name  = "${token}._domainkey.${var.domain_name}"
        value = "${token}.dkim.amazonses.com"
      }
    ]
    spf_record = {
      type  = "TXT"
      name  = var.domain_name
      value = "v=spf1 include:amazonses.com ~all"
    }
    dmarc_record = {
      type  = "TXT"
      name  = "_dmarc.${var.domain_name}"
      value = "v=DMARC1; p=quarantine; rua=mailto:${var.ses_bounce_email}"
    }
  } : null
}