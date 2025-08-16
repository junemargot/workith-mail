# EC2 모듈 출력 정의

output "instance_id" {
  description = "EC2 인스턴스 ID"
  value       = aws_instance.main.id
}

output "public_ip" {
  description = "인스턴스 퍼블릭 IP (Elastic IP)"
  value       = aws_eip.main.public_ip
}

output "private_ip" {
  description = "인스턴스 프라이빗 IP"
  value       = aws_instance.main.private_ip
}

output "public_dns" {
  description = "인스턴스 퍼블릭 DNS"
  value       = aws_instance.main.public_dns
}

output "instance_arn" {
  description = "인스턴스 ARN"
  value       = aws_instance.main.arn
}

output "availability_zone" {
  description = "인스턴스 가용영역"
  value       = aws_instance.main.availability_zone
}

output "eip_allocation_id" {
  description = "Elastic IP 할당 ID"
  value       = aws_eip.main.id
}

output "iam_role_arn" {
  description = "EC2 IAM 역할 ARN"
  value       = aws_iam_role.ec2_role.arn
}