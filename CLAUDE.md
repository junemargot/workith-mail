# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Language Preference

Please respond to users in Korean (한국어) while maintaining internal reasoning in English.

## Project Overview

**Workith Mail** - Enterprise email system supporting 10,000 users with secure, scalable cloud-native architecture.

**Current Phase**: Phase 1 MVP (4-week development plan in progress)

- OAuth2.0 Google authentication
- Basic mail send/receive functionality
- Mailbox and folder management
- Basic search capabilities

## Technology Stack

### Backend

- **Java 17 + Spring Boot 3.1**
- **Spring Security 6** with OAuth2 Client
- **PostgreSQL 15** (primary database)
- **Redis 7** (session management & caching)
- **Spring Data JPA** for data access
- **MinIO** (S3-compatible object storage for file attachments)

### Frontend

- **React 18 + TypeScript**
- **Vite** (build tool)
- **Tailwind CSS** (styling)
- **Zustand** (state management)
- **Axios** (API client)

### Infrastructure

- **Docker & Docker Compose** (local development)
- **Kubernetes** (production deployment - Phase 2)
- **MinIO Cluster** (4-node high availability setup)
- **HAProxy** (load balancer for MinIO)

## Common Development Commands

### Backend (Spring Boot)

```bash
# Run the application
./gradlew bootRun

# Run tests
./gradlew test

# Build the project
./gradlew build

# Clean and build
./gradlew clean build

# Run with specific profile
./gradlew bootRun --args='--spring.profiles.active=dev'
./gradlew bootRun --args='--spring.profiles.active=aws-dev'  # AWS SES 사용
./gradlew bootRun --args='--spring.profiles.active=aws-prod' # AWS SES 운영

# Check dependencies
./gradlew dependencies

# Run code quality checks (if configured)
./gradlew checkstyleMain
./gradlew spotbugsMain
```

### Frontend (React)

```bash
# Install dependencies
pnpm install

# Start development server
pnpm run dev

# Build for production
pnpm run build

# Run tests
pnpm run test

# Lint code
pnpm run lint

# Type check
pnpm run type-check

# Format code (if Biome.js is configured)
pnpm run format
```

### Docker Environment

```bash
# Start all services (PostgreSQL, Redis, MinIO)
docker-compose up -d

# Stop all services
docker-compose down

# View logs
docker-compose logs -f

# Reset database (careful!)
docker-compose down -v
docker-compose up -d

# MinIO specific commands
docker-compose logs -f minio
docker-compose exec minio mc admin info local
```

### Terraform Infrastructure

```bash
# Initialize Terraform
terraform init

# Plan changes
terraform plan

# Apply changes
terraform apply

# View outputs
terraform output

# SSH to EC2 instance
ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@43.200.102.221
# or using domain
ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@dev.workith.com

# Check EC2 instance status
aws ec2 describe-instances --instance-ids i-08379bd94005f2b90 --region ap-northeast-2
```

### Database Management

```bash
# Connect to PostgreSQL
docker exec -it workith-mail-postgres psql -U mail_user -d mail_db

# Run Flyway migrations
./gradlew flywayMigrate

# Check migration status
./gradlew flywayInfo

# Repair migration issues
./gradlew flywayRepair
```

## High-Level Architecture

### Service Architecture

The system follows a **microservices architecture** with the following core services:

1. **Authentication Service**: Handles OAuth2.0 Google login, JWT token management, and session control via Redis
2. **Mail Service**: Core email functionality using AWS SES for reliable delivery (bypasses port 25 restrictions)
   - Local: SMTP with MailHog
   - Dev/Prod: AWS SES with sandbox/production modes
3. **Search Service**: Email search functionality (will integrate Elasticsearch in Phase 2)
4. **Attachment Service**: MinIO-based file upload/download management with multipart support and ECM integration

### Data Flow

1. **Client → API Gateway → Service → Database**
2. All API requests go through Spring Security filters for authentication
3. JWT tokens are validated on each request
4. Session data is stored in Redis for fast access
5. Email data is persisted in PostgreSQL with proper indexing

### Key Design Patterns

- **Repository Pattern**: Data access abstraction via Spring Data JPA
- **Service Layer Pattern**: Business logic separated from controllers
- **DTO Pattern**: Data transfer objects for API communication
- **Builder Pattern**: For complex object construction
- **Async Processing**: Using @Async for mail sending operations

### Database Schema Core Entities

- **users**: User accounts and profiles
- **messages**: Email messages with metadata
- **mailboxes**: User mailbox folders (inbox, sent, trash, custom)
- **attachments**: File attachment information
- **organizations**: Department and organizational structure

## Development Workflow

### Week 1 Focus: Environment Setup & Database Design

- Spring Boot and React project initialization
- Docker environment configuration
- Database schema design and JPA entities
- Basic MVC structure setup

### Week 2 Focus: Authentication System

- Google OAuth2.0 integration
- JWT token implementation
- User management system
- Redis session management

### Week 3 Focus: Mail Core Features

- Mail composition and sending
- Mailbox management APIs
- Mail retrieval and viewing
- Basic search implementation

### Week 4 Focus: Frontend Integration

- React UI components for mail client
- API integration with backend
- State management with Zustand
- Testing and bug fixes

## API Structure

Base URL: `http://localhost:8080/api/v1`

### Authentication Endpoints

- `GET /oauth2/authorization/google` - Initiate Google OAuth2
- `POST /auth/logout` - Logout user
- `GET /auth/me` - Get current user info
- `POST /auth/refresh` - Refresh JWT token

### Mail Endpoints

- `GET /messages` - List messages
- `GET /messages/{id}` - Get message details
- `POST /messages` - Send new message
- `DELETE /messages/{id}` - Delete message
- `PUT /messages/{id}/read` - Mark as read

### Mailbox Endpoints

- `GET /mailboxes` - List user mailboxes
- `POST /mailboxes` - Create new folder
- `PUT /mailboxes/{id}` - Update folder
- `DELETE /mailboxes/{id}` - Delete folder

### Attachment Endpoints

- `POST /attachments/upload` - Simple file upload
- `POST /attachments/multipart/init` - Initialize multipart upload
- `POST /attachments/multipart/{uploadId}/complete` - Complete multipart upload
- `GET /attachments/{id}/download-url` - Get download URL
- `GET /attachments/{id}/download` - Direct download
- `GET /attachments/{id}/thumbnail` - Get thumbnail

## Security Considerations

- All endpoints except OAuth2 login require JWT authentication
- CORS is configured for frontend communication
- Passwords are never stored (OAuth2 only in Phase 1)
- XSS protection via content sanitization
- CSRF protection enabled via Spring Security

## Testing Strategy

### Backend Testing

- Unit tests for services and repositories
- Integration tests for controllers
- Security tests for authentication flows
- Use `@SpringBootTest` for full context tests
- Mock external dependencies with Mockito

### Frontend Testing

- Component tests with React Testing Library
- Integration tests for API calls
- E2E tests with Cypress (Phase 2)

## Performance Guidelines

- Database queries should use proper indexing
- Implement pagination for list endpoints (default 20 items)
- Use Redis caching for frequently accessed data
- Async processing for email sending
- Connection pooling for database connections

## Reference for development

### Common Rules

- Korean comment on the code abundantly
- Linter, formatter rules
- dev, prod environment properly distinguished
- The API schema between the backend and the front end is being unified in the Open API standard.

### Backend Rules

- Use gradle

### Frontend Rules

- The frontend server port is always 3001. If you are in use, kill the 3001 process and run it again
- Use Typescript
- Use Pnpm
- Use uuidV7
- Use Lucid icon
- Don't use "any" type in frontend

## Deployed Infrastructure

### AWS Resources (Development Environment)
- **EC2 Instance**: `i-08379bd94005f2b90` (t4g.small, ARM-based)
- **Public IP**: `43.200.102.221`
- **Domain**: `dev.workith.com`
- **VPC**: `vpc-0cf549b5ba00bb1cf` (10.0.0.0/16)
- **Region**: `ap-northeast-2` (Seoul)

### Service URLs
- **Application**: https://dev.workith.com
- **MailHog UI**: http://43.200.102.221:8025
- **MinIO Console**: http://43.200.102.221:9001
- **Swagger API Docs**: https://dev.workith.com/swagger-ui.html

### Cost Optimization
- **Auto-shutdown**: Weekdays 09:00-19:00 KST only
- **Lambda Scheduler**: Automatic start/stop
- **Estimated Cost**: ~$12-15/month (weekday operation)

## Known Issues & TODOs

### Current Deployment Issues
- **EventBridge Cron Expression**: Invalid cron format for Lambda scheduler (needs fixing)
- **SNS Topic**: Disabled due to insufficient permissions (CloudWatch alarms unavailable)
- **DLM Backup Policy**: Disabled due to insufficient permissions (manual backups required)
- **DynamoDB State Lock**: Not configured due to permissions (single developer environment OK)

### Phase 1 MVP

- AWS SES integration for relay host (포트 25 제한 우회)
- MinIO-based file attachment system
- Search is basic SQL-based (Elasticsearch in Phase 2)
- Mobile app not included (Phase 2)

### Phase 2 Enhancements

- SAML 2.0 SSO integration
- ECM system integration for hybrid attachment mode
- DRM protection for sensitive emails
- Advanced search with Elasticsearch
- Mobile applications (Flutter)
- Production Kubernetes deployment
- MinIO intelligent tiering and advanced features

## IMPORTANT RULE

- When running the shell command, always check the current path and run
- When the nginx setting is changed, it is always applied to the code below @nginx/
- SSL is always applied in Dev/PROD environment
- @docker-compose.aws*.yml file is also applied to local
- PostFix and Dovecot are the first priority
- Do not send and receive email directly with AWS SES
- Use AWS SES as a relay server
- In AWS, S3 is replaced by minio, and Lambda wants to reduce the dependence of AWS as possible by processing it in EC2. 