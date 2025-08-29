FROM ubuntu:22.04

# 한국 시간대 설정
ENV TZ=Asia/Seoul
RUN ln -snf /usr/share/zoneinfo/$TZ /etc/localtime && echo $TZ > /etc/timezone

# 필수 패키지 설치
RUN apt-get update && apt-get install -y \
    dovecot-core \
    dovecot-imapd \
    dovecot-pop3d \
    dovecot-lmtpd \
    dovecot-pgsql \
    dovecot-sieve \
    dovecot-managesieved \
    postgresql-client \
    ca-certificates \
    supervisor \
    rsyslog \
    && apt-get clean \
    && rm -rf /var/lib/apt/lists/*

# 사용자 및 그룹 생성
RUN groupadd -g 5000 vmail && \
    useradd -g vmail -u 5000 vmail -d /var/mail -m

# 디렉토리 생성
RUN mkdir -p /var/mail/vhosts/workith.com \
    /etc/dovecot/conf.d \
    /var/log/dovecot \
    /var/run/dovecot \
    && chown -R vmail:vmail /var/mail \
    && chmod -R 770 /var/mail

# Supervisor 설정
COPY supervisord.conf /etc/supervisor/conf.d/supervisord.conf

# Dovecot 설정 파일
COPY dovecot.conf /etc/dovecot/dovecot.conf
COPY conf.d/* /etc/dovecot/conf.d/

# 시작 스크립트
COPY entrypoint.sh /usr/local/bin/
RUN chmod +x /usr/local/bin/entrypoint.sh

# 볼륨
VOLUME ["/var/mail", "/etc/dovecot"]

# 포트 노출
EXPOSE 110 143 993 995 4190 12345

# 엔트리포인트
ENTRYPOINT ["/usr/local/bin/entrypoint.sh"]