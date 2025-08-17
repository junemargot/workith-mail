# ECR (Elastic Container Registry) 저장소 구성
# Docker 이미지 저장을 위한 AWS ECR 레포지토리

# Backend 애플리케이션용 ECR 저장소
resource "aws_ecr_repository" "backend" {
  name                 = "workith-mail-backend"
  image_tag_mutability = "MUTABLE"

  # 이미지 스캔 설정 (보안 취약점 검사)
  image_scanning_configuration {
    scan_on_push = true
  }

  # 암호화 설정
  encryption_configuration {
    encryption_type = "AES256"
  }

  tags = {
    Name        = "workith-mail-backend"
    Environment = var.environment
    Application = "workith-mail"
    Component   = "backend"
  }
}

# Frontend 애플리케이션용 ECR 저장소
resource "aws_ecr_repository" "frontend" {
  name                 = "workith-mail-frontend"
  image_tag_mutability = "MUTABLE"

  # 이미지 스캔 설정 (보안 취약점 검사)
  image_scanning_configuration {
    scan_on_push = true
  }

  # 암호화 설정
  encryption_configuration {
    encryption_type = "AES256"
  }

  tags = {
    Name        = "workith-mail-frontend"
    Environment = var.environment
    Application = "workith-mail"
    Component   = "frontend"
  }
}

# Backend ECR 라이프사이클 정책 (이미지 보관 정책)
resource "aws_ecr_lifecycle_policy" "backend" {
  repository = aws_ecr_repository.backend.name

  policy = jsonencode({
    rules = [
      {
        rulePriority = 1
        description  = "최근 10개 이미지만 보관"
        selection = {
          tagStatus   = "any"
          countType   = "imageCountMoreThan"
          countNumber = 10
        }
        action = {
          type = "expire"
        }
      }
    ]
  })
}

# Frontend ECR 라이프사이클 정책
resource "aws_ecr_lifecycle_policy" "frontend" {
  repository = aws_ecr_repository.frontend.name

  policy = jsonencode({
    rules = [
      {
        rulePriority = 1
        description  = "최근 10개 이미지만 보관"
        selection = {
          tagStatus   = "any"
          countType   = "imageCountMoreThan"
          countNumber = 10
        }
        action = {
          type = "expire"
        }
      }
    ]
  })
}

# GitHub Actions가 ECR에 푸시할 수 있도록 정책 설정
data "aws_iam_policy_document" "ecr_policy" {
  statement {
    sid    = "AllowPushPull"
    effect = "Allow"

    principals {
      type = "AWS"
      identifiers = [
        "arn:aws:iam::${data.aws_caller_identity.current.account_id}:root"
      ]
    }

    actions = [
      "ecr:GetDownloadUrlForLayer",
      "ecr:BatchGetImage",
      "ecr:BatchCheckLayerAvailability",
      "ecr:PutImage",
      "ecr:InitiateLayerUpload",
      "ecr:UploadLayerPart",
      "ecr:CompleteLayerUpload",
      "ecr:DescribeRepositories",
      "ecr:GetRepositoryPolicy",
      "ecr:ListImages",
      "ecr:DeleteRepository",
      "ecr:BatchDeleteImage",
      "ecr:SetRepositoryPolicy",
      "ecr:DeleteRepositoryPolicy"
    ]
  }
}

# 현재 AWS 계정 정보 가져오기
data "aws_caller_identity" "current" {}

# Backend ECR 저장소 정책 적용
resource "aws_ecr_repository_policy" "backend" {
  repository = aws_ecr_repository.backend.name
  policy     = data.aws_iam_policy_document.ecr_policy.json
}

# Frontend ECR 저장소 정책 적용
resource "aws_ecr_repository_policy" "frontend" {
  repository = aws_ecr_repository.frontend.name
  policy     = data.aws_iam_policy_document.ecr_policy.json
}