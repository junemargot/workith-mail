# 보안 그룹 모듈 출력 정의

output "web_security_group_id" {
  description = "웹 서비스용 보안 그룹 ID"
  value       = aws_security_group.web.id
}

output "ssh_security_group_id" {
  description = "SSH 접근용 보안 그룹 ID"
  value       = aws_security_group.ssh.id
}

output "database_security_group_id" {
  description = "데이터베이스용 보안 그룹 ID"
  value       = aws_security_group.database.id
}

output "alb_security_group_id" {
  description = "로드밸런서용 보안 그룹 ID"
  value       = aws_security_group.alb.id
}