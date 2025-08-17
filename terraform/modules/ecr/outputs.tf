# ECR 모듈 출력값

output "backend_repository_url" {
  description = "Backend ECR 저장소 URL"
  value       = aws_ecr_repository.backend.repository_url
}

output "backend_repository_arn" {
  description = "Backend ECR 저장소 ARN"
  value       = aws_ecr_repository.backend.arn
}

output "backend_repository_name" {
  description = "Backend ECR 저장소 이름"
  value       = aws_ecr_repository.backend.name
}

output "frontend_repository_url" {
  description = "Frontend ECR 저장소 URL"
  value       = aws_ecr_repository.frontend.repository_url
}

output "frontend_repository_arn" {
  description = "Frontend ECR 저장소 ARN"
  value       = aws_ecr_repository.frontend.arn
}

output "frontend_repository_name" {
  description = "Frontend ECR 저장소 이름"
  value       = aws_ecr_repository.frontend.name
}

output "registry_id" {
  description = "ECR 레지스트리 ID"
  value       = aws_ecr_repository.backend.registry_id
}