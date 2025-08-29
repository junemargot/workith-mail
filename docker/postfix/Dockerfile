FROM debian:bullseye-slim

# 한국 시간대 설정
ENV TZ=Asia/Seoul
RUN ln -snf /usr/share/zoneinfo/$TZ /etc/localtime && echo $TZ > /etc/timezone

# Postfix 사전 설정 (대화형 프롬프트 방지)
RUN echo "postfix postfix/mailname string mail.workith.com" | debconf-set-selections && \
    echo "postfix postfix/main_mailer_type string 'Internet Site'" | debconf-set-selections

# 필수 패키지 설치 (비대화형 모드)
RUN DEBIAN_FRONTEND=noninteractive apt-get update && \
    DEBIAN_FRONTEND=noninteractive apt-get install -y \
    postfix \
    postfix-pgsql \
    postfix-pcre \
    libsasl2-modules \
    sasl2-bin \
    opendkim \
    opendkim-tools \
    supervisor \
    rsyslog \
    procps \
    netcat \
    postgresql-client \
    ca-certificates \
    && rm -rf /var/lib/apt/lists/*

# Postfix 설정 디렉토리 생성
RUN mkdir -p /etc/postfix/sql /var/spool/postfix/private /var/mail/vhosts

# Supervisor 설정
COPY supervisord.conf /etc/supervisor/conf.d/supervisord.conf

# Postfix 설정 파일
COPY main.cf /etc/postfix/main.cf
COPY master.cf /etc/postfix/master.cf
# MailHog EHLO 키워드 비활성화 설정
COPY mailhog_discard_ehlo /etc/postfix/mailhog_discard_ehlo

# PostgreSQL 쿼리 맵 파일
COPY sql/*.cf /etc/postfix/sql/

# 실행 스크립트
COPY docker-entrypoint.sh /docker-entrypoint.sh
RUN chmod +x /docker-entrypoint.sh

# SMTP 포트
EXPOSE 25 587 465

# 볼륨
VOLUME ["/var/mail", "/var/spool/postfix", "/etc/postfix"]

ENTRYPOINT ["/docker-entrypoint.sh"]
CMD ["supervisord", "-c", "/etc/supervisor/conf.d/supervisord.conf"]