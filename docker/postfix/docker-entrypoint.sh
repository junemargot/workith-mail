#!/bin/bash
set -e

echo "Starting Postfix configuration for AWS SES relay..."

# 환경변수 기본값 설정
MAIL_DOMAIN=${MAIL_DOMAIN:-wrkth.in}
MAIL_HOSTNAME=${MAIL_HOSTNAME:-mail.wrkth.in}
RELAY_HOST=${RELAY_HOST:-email-smtp.ap-northeast-2.amazonaws.com}
RELAY_PORT=${RELAY_PORT:-587}
MESSAGE_SIZE_LIMIT=${MESSAGE_SIZE_LIMIT:-52428800}
MAILBOX_SIZE_LIMIT=${MAILBOX_SIZE_LIMIT:-1073741824}

# main.cf 템플릿에서 실제 설정 파일 생성
cp /etc/postfix/main.cf.template /etc/postfix/main.cf

# 환경변수로 설정 파일 업데이트
sed -i "s/{{MAIL_DOMAIN}}/${MAIL_DOMAIN}/g" /etc/postfix/main.cf
sed -i "s/{{MAIL_HOSTNAME}}/${MAIL_HOSTNAME}/g" /etc/postfix/main.cf
sed -i "s/{{RELAY_HOST}}/${RELAY_HOST}/g" /etc/postfix/main.cf
sed -i "s/{{RELAY_PORT}}/${RELAY_PORT}/g" /etc/postfix/main.cf
sed -i "s/{{MESSAGE_SIZE_LIMIT}}/${MESSAGE_SIZE_LIMIT}/g" /etc/postfix/main.cf
sed -i "s/{{MAILBOX_SIZE_LIMIT}}/${MAILBOX_SIZE_LIMIT}/g" /etc/postfix/main.cf

# AWS SES SMTP 인증 설정
if [ ! -z "${AWS_ACCESS_KEY_ID}" ] && [ ! -z "${AWS_SECRET_ACCESS_KEY}" ]; then
    echo "Configuring AWS SES authentication..."
    
    # SASL 패스워드 파일 생성
    echo "[${RELAY_HOST}]:${RELAY_PORT} ${AWS_ACCESS_KEY_ID}:${AWS_SECRET_ACCESS_KEY}" > /etc/postfix/sasl/sasl_passwd
    
    # 파일 권한 설정
    chmod 600 /etc/postfix/sasl/sasl_passwd
    
    # 패스워드 DB 생성
    postmap /etc/postfix/sasl/sasl_passwd
    
    # main.cf에 SASL 설정 추가
    cat >> /etc/postfix/main.cf << EOF

# AWS SES SASL Authentication
smtp_sasl_auth_enable = yes
smtp_sasl_security_options = noanonymous
smtp_sasl_password_maps = hash:/etc/postfix/sasl/sasl_passwd
smtp_use_tls = yes
smtp_tls_security_level = encrypt
smtp_tls_note_starttls_offer = yes
EOF
fi

# PostgreSQL 연결 설정
if [ ! -z "${DB_HOST}" ]; then
    echo "Configuring PostgreSQL virtual user queries..."
    
    for file in /etc/postfix/sql/*.cf; do
        sed -i "s/{{DB_HOST}}/${DB_HOST}/g" $file
        sed -i "s/{{DB_NAME}}/${DB_NAME}/g" $file
        sed -i "s/{{DB_USER}}/${DB_USER}/g" $file
        sed -i "s/{{DB_PASSWORD}}/${DB_PASSWORD}/g" $file
    done
fi

# 커스텀 설정 파일이 있으면 복사
if [ -d "/etc/postfix/custom" ]; then
    echo "Applying custom configuration..."
    cp -f /etc/postfix/custom/*.cf /etc/postfix/ 2>/dev/null || true
fi

# Postfix 디렉토리 권한 설정
chown -R postfix:postfix /var/spool/postfix
chown -R postfix:postfix /var/mail

# Postfix 별칭 데이터베이스 생성
newaliases

# rsyslog 시작 (로깅용)
rsyslogd -n &

echo "Postfix configuration completed!"
echo "Domain: ${MAIL_DOMAIN}"
echo "Hostname: ${MAIL_HOSTNAME}"
echo "Relay Host: ${RELAY_HOST}:${RELAY_PORT}"

# supervisord로 제어 넘김
exec "$@"