# AWS SES 메일 서버 설정

## 개요
AWS EC2에서 포트 25가 차단되어 있어 직접 메일 전송이 불가능합니다. 
따라서 AWS SES를 SMTP 릴레이 서버로 사용하여 메일을 전송하도록 구성했습니다.

## 아키텍처
```
Backend (Spring Boot) 
    ↓ (포트 25, STARTTLS 비활성화)
Postfix (로컬 SMTP) 
    ↓ (AWS SES 릴레이, 포트 587, STARTTLS)
AWS SES 
    ↓
외부 메일 서버
```

## AWS SES SMTP 자격 증명

### IAM 사용자 정보
- **Access Key ID**: AKIA5TY5K4APWNP4EOLT
- **Secret Access Key**: BCXFnx6mk7AjkVr/OzxlSuXARILMOpXX+7V5F4CwMXJp

### SES SMTP 자격 증명 (변환됨)
- **SMTP Username**: AKIA5TY5K4APWNP4EOLT
- **SMTP Password**: BEeK8oxIWqwqGzF8u7o+mttKhATtvfP5+5UXWlsmukY/
- **SMTP Endpoint**: email-smtp.ap-northeast-2.amazonaws.com
- **SMTP Port**: 587
- **Encryption**: STARTTLS

## 확인된 이메일 주소
- joonsung.um@gmail.com (SES Sandbox에서 확인됨)

## Postfix 설정

### 주요 설정 (main.cf.ses)
```conf
# AWS SES 릴레이 설정
relayhost = [email-smtp.ap-northeast-2.amazonaws.com]:587
smtp_sasl_auth_enable = yes
smtp_sasl_security_options = noanonymous
smtp_sasl_password_maps = hash:/etc/postfix/sasl_passwd
smtp_use_tls = yes
smtp_tls_security_level = encrypt

# DNS 설정 - 중요!
disable_dns_lookups = no
smtp_dns_support_level = enabled
smtp_host_lookup = dns, native
```

### DNS 문제 해결
Postfix가 chroot 환경에서 실행되므로 DNS 해결을 위해 다음 파일들을 복사:
- /etc/resolv.conf → /var/spool/postfix/etc/resolv.conf
- /etc/services → /var/spool/postfix/etc/services
- /etc/hosts → /var/spool/postfix/etc/hosts
- Google DNS (8.8.8.8, 8.8.4.4) 추가

## Backend 설정

### application-aws-dev.yml
```yaml
spring:
  mail:
    host: postfix
    port: 25
    username: ""
    password: ""
    properties:
      mail:
        smtp:
          auth: false
          starttls:
            enable: false
            required: false
```

## Docker Compose 설정

### 환경 변수 (docker-compose.aws-mail-server.yml)
```yaml
postfix:
  environment:
    AWS_ACCESS_KEY_ID: AKIA5TY5K4APWNP4EOLT
    AWS_SECRET_ACCESS_KEY: BCXFnx6mk7AjkVr/OzxlSuXARILMOpXX+7V5F4CwMXJp
```

## 테스트 방법

### 1. Postfix 연결 테스트
```bash
docker exec -it workith-mail-postfix bash
echo "Test email" | mail -s "Test Subject" recipient@example.com
tail -f /var/log/mail/mail.log
```

### 2. Backend에서 메일 전송 테스트
애플리케이션에서 메일 전송 기능을 통해 테스트

### 3. 로그 확인
```bash
# Postfix 로그
docker logs -f workith-mail-postfix

# Backend 로그
docker logs -f workith-mail-backend | grep -i mail
```

## 문제 해결

### DNS 해결 실패
```
status=deferred (unable to look up host email-smtp.ap-northeast-2.amazonaws.com)
```
해결: DNS 설정 파일을 chroot 환경으로 복사, Google DNS 추가

### SASL 인증 실패
```
535 Authentication Credentials Invalid
```
해결: IAM 자격 증명을 SES SMTP 패스워드로 변환

### 이메일 주소 미확인
```
554 Message rejected: Email address is not verified
```
해결: SES 콘솔에서 발신자 이메일 주소 확인

## 배포 명령어

### AWS 서버에서 서비스 재시작
```bash
ssh -i ~/.ssh/workith-mail-dev.pem ec2-user@43.200.102.221

# Docker 컨테이너 재시작
docker-compose -f docker-compose.aws-mail-server.yml down postfix
docker-compose -f docker-compose.aws-mail-server.yml up -d --build postfix

# 전체 서비스 재시작
docker-compose -f docker-compose.aws-mail-server.yml down
docker-compose -f docker-compose.aws-mail-server.yml up -d --build
```

## 참고 사항

1. **SES Sandbox 모드**: 현재 SES는 샌드박스 모드로, 확인된 이메일 주소로만 전송 가능
2. **프로덕션 전환**: 프로덕션 사용을 위해서는 AWS에 SES 샌드박스 해제 요청 필요
3. **일일 전송 한도**: 샌드박스 모드에서는 일일 200개 이메일, 초당 1개 제한
4. **보안**: SMTP 자격 증명은 환경 변수나 시크릿 매니저를 통해 관리 권장

## 변경 이력

### 2024-01-XX
- Postfix DNS 문제 해결
- AWS SES 릴레이 설정 구현
- SES SMTP 자격 증명 생성 및 적용
- Docker 이미지 및 설정 파일 업데이트