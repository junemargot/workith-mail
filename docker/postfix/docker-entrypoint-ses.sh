#!/bin/bash
set -e

echo "Starting Postfix with AWS SES Relay..."

# AWS 자격 증명 확인
if [ -z "${AWS_ACCESS_KEY_ID}" ] || [ -z "${AWS_SECRET_ACCESS_KEY}" ]; then
    echo "Error: AWS credentials not set!"
    echo "Please set AWS_ACCESS_KEY_ID and AWS_SECRET_ACCESS_KEY environment variables"
    exit 1
fi

# Postfix 디렉토리 권한 수정
chown -R postfix:postfix /var/spool/postfix
chown -R postfix:postfix /var/lib/postfix
chmod -R 755 /var/spool/postfix

# SASL 인증 파일 생성
echo "[email-smtp.ap-northeast-2.amazonaws.com]:587 ${AWS_ACCESS_KEY_ID}:${AWS_SECRET_ACCESS_KEY}" > /etc/postfix/sasl_passwd
postmap /etc/postfix/sasl_passwd
chmod 600 /etc/postfix/sasl_passwd /etc/postfix/sasl_passwd.db
chown postfix:postfix /etc/postfix/sasl_passwd*

# 가상 별칭 파일 생성
touch /etc/postfix/virtual
postmap /etc/postfix/virtual
chown postfix:postfix /etc/postfix/virtual*

# DNS 설정 파일을 chroot 환경으로 복사
mkdir -p /var/spool/postfix/etc
cp /etc/resolv.conf /var/spool/postfix/etc/resolv.conf || true
cp /etc/services /var/spool/postfix/etc/services || true
cp /etc/hosts /var/spool/postfix/etc/hosts || true
cp /etc/nsswitch.conf /var/spool/postfix/etc/nsswitch.conf || true

# Google DNS 추가
echo "nameserver 8.8.8.8" >> /var/spool/postfix/etc/resolv.conf
echo "nameserver 8.8.4.4" >> /var/spool/postfix/etc/resolv.conf

# SSL 인증서 디렉토리 복사
mkdir -p /var/spool/postfix/usr/lib/ssl /var/spool/postfix/etc/ssl
cp -r /usr/lib/ssl/certs /var/spool/postfix/usr/lib/ssl/ 2>/dev/null || true
cp -r /etc/ssl/certs /var/spool/postfix/etc/ssl/ 2>/dev/null || true

# 로그 디렉토리 생성
mkdir -p /var/log/mail
touch /var/log/mail/mail.log /var/log/mail/mail.err /var/log/mail/mail.warn
chown -R syslog:adm /var/log/mail

# rsyslog 설정
cat > /etc/rsyslog.d/50-postfix.conf << RSYSLOG
mail.*                          -/var/log/mail/mail.log
mail.err                        /var/log/mail/mail.err
mail.warn                       -/var/log/mail/mail.warn
RSYSLOG

# rsyslog 시작 (백그라운드)
rsyslogd || true

echo "Configuration complete. Starting Postfix..."
echo "Relay: AWS SES (email-smtp.ap-northeast-2.amazonaws.com:587)"
echo "DNS: Enabled with Google DNS fallback"

# Postfix 시작
postfix start

# 로그 모니터링하며 실행 유지
tail -f /var/log/mail/mail.log /var/log/mail/mail.err
