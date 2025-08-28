#!/bin/bash
set -e

MAIL_DOMAIN=${MAIL_DOMAIN:-wrkth.in}
DKIM_SELECTOR=${DKIM_SELECTOR:-default}

# OpenDKIM 설정
cat > /etc/opendkim.conf <<EOF
# 기본 설정
Syslog                  yes
SyslogSuccess           yes
LogWrites               yes
Canonicalization        relaxed/simple
Mode                    sv
SubDomains              yes
OversignHeaders         From

# 네트워크 설정
Socket                  inet:8891@0.0.0.0
PidFile                 /var/run/opendkim/opendkim.pid

# 신뢰할 호스트
ExternalIgnoreList      refile:/etc/opendkim/TrustedHosts
InternalHosts           refile:/etc/opendkim/TrustedHosts

# 키 설정
KeyTable                refile:/etc/opendkim/KeyTable
SigningTable            refile:/etc/opendkim/SigningTable

# 기타 설정
UserID                  opendkim:opendkim
UMask                   002
EOF

# TrustedHosts 설정
cat > /etc/opendkim/TrustedHosts <<EOF
127.0.0.1
localhost
::1
172.0.0.0/8
*.$MAIL_DOMAIN
EOF

# KeyTable 설정
cat > /etc/opendkim/KeyTable <<EOF
$DKIM_SELECTOR._domainkey.$MAIL_DOMAIN $MAIL_DOMAIN:$DKIM_SELECTOR:/etc/opendkim/keys/$MAIL_DOMAIN/$DKIM_SELECTOR.private
EOF

# SigningTable 설정
cat > /etc/opendkim/SigningTable <<EOF
*@$MAIL_DOMAIN $DKIM_SELECTOR._domainkey.$MAIL_DOMAIN
EOF

# DKIM 키 생성 (없을 경우)
if [ ! -f "/etc/opendkim/keys/$MAIL_DOMAIN/$DKIM_SELECTOR.private" ]; then
    echo "Generating DKIM keys for $MAIL_DOMAIN..."
    mkdir -p /etc/opendkim/keys/$MAIL_DOMAIN
    cd /etc/opendkim/keys/$MAIL_DOMAIN
    opendkim-genkey -s $DKIM_SELECTOR -d $MAIL_DOMAIN -b 2048
    chown -R opendkim:opendkim /etc/opendkim/keys
    chmod 600 /etc/opendkim/keys/$MAIL_DOMAIN/$DKIM_SELECTOR.private
    
    echo "DKIM key generated. Add the following TXT record to your DNS:"
    echo "---"
    cat /etc/opendkim/keys/$MAIL_DOMAIN/$DKIM_SELECTOR.txt
    echo "---"
fi

# PID 디렉토리 생성
mkdir -p /var/run/opendkim
chown opendkim:opendkim /var/run/opendkim

echo "Starting OpenDKIM..."
exec "$@"