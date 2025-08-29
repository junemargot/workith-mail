#!/bin/bash
set -e

# 이전 실행에서 남은 소켓 파일 정리
rm -f /var/run/dovecot/*
rm -f /var/spool/dovecot/*

# 필요한 디렉토리 생성
mkdir -p /var/run/dovecot
mkdir -p /var/spool/dovecot

# Dovecot 설정 업데이트
if [ ! -z "$MAIL_DOMAIN" ]; then
    sed -i "s/wrkth.in/$MAIL_DOMAIN/g" /etc/dovecot/conf.d/*.conf 2>/dev/null || true
fi

# SSL 인증서 경로 설정
if [ ! -z "$SSL_CERT" ] && [ ! -z "$SSL_KEY" ]; then
    echo "Using provided SSL certificates..."
    # SSL 설정 업데이트
    cat > /etc/dovecot/conf.d/10-ssl.conf << SSLCONF
ssl = yes
ssl_cert = <$SSL_CERT
ssl_key = <$SSL_KEY
ssl_min_protocol = TLSv1.2
ssl_cipher_list = ECDHE-RSA-AES128-GCM-SHA256:ECDHE-RSA-AES256-GCM-SHA384
ssl_prefer_server_ciphers = yes
SSLCONF
else
    echo "Warning: SSL certificates not configured, using plain text connections..."
    echo "ssl = no" > /etc/dovecot/conf.d/10-ssl.conf
fi

# 10-master.conf 파일 덮어쓰기 - Dovecot 자체 경로 사용
cat > /etc/dovecot/conf.d/10-master.conf << 'MASTERCONF'
# Master 설정 파일
service imap-login {
  inet_listener imap {
    port = 143
  }
  inet_listener imaps {
    port = 993
    ssl = yes
  }
}

service pop3-login {
  inet_listener pop3 {
    port = 110
  }
  inet_listener pop3s {
    port = 995
    ssl = yes
  }
}

service lmtp {
  inet_listener lmtp {
    port = 24
  }
}

service auth {
  unix_listener auth-userdb {
    mode = 0666
    user = vmail
    group = vmail
  }
  
  # Auth process user
  user = dovecot
}

service auth-worker {
  user = vmail
}
MASTERCONF

# 10-auth.conf 파일도 업데이트
cat > /etc/dovecot/conf.d/10-auth.conf << 'AUTHCONF'
# 인증 설정
auth_mechanisms = plain login

# 간단한 정적 사용자 설정
passdb {
  driver = static
  args = password=$2y$10$8EeZ1kMvC5aYCOOJ0kyKmuiTKvNMvHdh1pYhxCvFJUIGZqQlSZPyi
}

userdb {
  driver = static
  args = uid=vmail gid=vmail home=/var/mail/%u
}
AUTHCONF

# 메일 디렉토리 권한 설정
chown -R vmail:vmail /var/mail
chmod -R 770 /var/mail

# Dovecot 시작
exec dovecot -F
