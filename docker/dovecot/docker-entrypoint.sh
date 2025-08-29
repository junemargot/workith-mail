#!/bin/bash
set -e

echo "Starting Dovecot Mail Server..."

# 환경 변수 기본값 설정
MAIL_DOMAIN=${MAIL_DOMAIN:-wrkth.in}
DB_HOST=${DB_HOST:-postgres}
DB_PORT=${DB_PORT:-5432}
DB_NAME=${DB_NAME:-mail_db}
DB_USER=${DB_USER:-mail_user}
DB_PASSWORD=${DB_PASSWORD:-mail_password}

# PostgreSQL 연결 대기
echo "Waiting for PostgreSQL..."
while ! nc -z $DB_HOST $DB_PORT; do
    sleep 1
done
echo "PostgreSQL is ready!"

# 메일 사용자 생성
groupadd -g 5000 vmail 2>/dev/null || true
useradd -u 5000 -g 5000 -s /usr/sbin/nologin -d /var/mail vmail 2>/dev/null || true

# Postfix 사용자 생성 (SASL 인증용)
groupadd -g 105 postfix 2>/dev/null || true
useradd -u 105 -g 105 -s /usr/sbin/nologin -d /var/spool/postfix postfix 2>/dev/null || true

# 메일 디렉토리 생성 및 권한 설정
mkdir -p /var/mail/vhosts/$MAIL_DOMAIN
chown -R vmail:vmail /var/mail
chmod -R 770 /var/mail

# Dovecot 런타임 디렉토리
mkdir -p /var/run/dovecot
chown -R dovecot:dovecot /var/run/dovecot

# 자체 서명 인증서 생성 (테스트용)
if [ ! -f /etc/ssl/certs/dovecot.pem ]; then
    echo "Generating self-signed certificate..."
    openssl req -x509 -nodes -days 365 -newkey rsa:2048 \
        -keyout /etc/ssl/private/dovecot.key \
        -out /etc/ssl/certs/dovecot.pem \
        -subj "/C=KR/ST=Seoul/L=Seoul/O=Workith/CN=mail.$MAIL_DOMAIN"
    chmod 400 /etc/ssl/private/dovecot.key
fi

# DH 파라미터 생성 (SSL용)
if [ ! -f /etc/dovecot/dh.pem ]; then
    echo "Generating DH parameters (this may take a while)..."
    openssl dhparam -out /etc/dovecot/dh.pem 2048
fi

# SQL 쿼리 설정 파일 생성
cat > /etc/dovecot/dovecot-sql.conf.ext <<EOF
driver = pgsql
connect = host=$DB_HOST dbname=$DB_NAME user=$DB_USER password=$DB_PASSWORD
default_pass_scheme = BLF-CRYPT

# 사용자 쿼리
password_query = \\
  SELECT email as user, password, \\
    '/var/mail/vhosts/%d/%n' as userdb_home, \\
    'maildir:/var/mail/vhosts/%d/%n/Maildir' as userdb_mail, \\
    5000 as userdb_uid, 5000 as userdb_gid \\
  FROM virtual_users WHERE email = '%u' AND active = true

# 사용자 정보 쿼리
user_query = \\
  SELECT '/var/mail/vhosts/%d/%n' as home, \\
    'maildir:/var/mail/vhosts/%d/%n/Maildir' as mail, \\
    5000 AS uid, 5000 AS gid, \\
    concat('*:storage=', quota, 'M') AS quota_rule \\
  FROM virtual_users WHERE email = '%u' AND active = true

# 반복 쿼리 (모든 사용자 나열)
iterate_query = SELECT email as user FROM virtual_users WHERE active = true
EOF

# Postfix SASL 인증 소켓 생성
mkdir -p /var/spool/postfix/private
chown -R postfix:postfix /var/spool/postfix/private 2>/dev/null || true

echo "Dovecot configuration complete. Starting server..."

# Dovecot 시작
exec "$@"