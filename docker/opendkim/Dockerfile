FROM ubuntu:22.04

# 한국 시간대 설정
ENV TZ=Asia/Seoul
RUN ln -snf /usr/share/zoneinfo/$TZ /etc/localtime && echo $TZ > /etc/timezone

# 필수 패키지 설치
RUN apt-get update && apt-get install -y \
    opendkim \
    opendkim-tools \
    openssl \
    ca-certificates \
    supervisor \
    && apt-get clean \
    && rm -rf /var/lib/apt/lists/*

# OpenDKIM 사용자 생성
RUN useradd -r -s /bin/false opendkim

# 디렉토리 생성
RUN mkdir -p /etc/opendkim/keys/workith.com \
    /var/run/opendkim \
    /var/log/opendkim \
    && chown -R opendkim:opendkim /etc/opendkim /var/run/opendkim /var/log/opendkim \
    && chmod -R 700 /etc/opendkim/keys

# OpenDKIM 설정 파일
COPY opendkim.conf /etc/opendkim.conf
COPY KeyTable /etc/opendkim/KeyTable
COPY SigningTable /etc/opendkim/SigningTable
COPY TrustedHosts /etc/opendkim/TrustedHosts

# Supervisor 설정
COPY supervisord.conf /etc/supervisor/conf.d/supervisord.conf

# 시작 스크립트
COPY entrypoint.sh /usr/local/bin/
RUN chmod +x /usr/local/bin/entrypoint.sh

# 볼륨
VOLUME ["/etc/opendkim/keys"]

# 포트 노출
EXPOSE 8891

# 엔트리포인트
ENTRYPOINT ["/usr/local/bin/entrypoint.sh"]