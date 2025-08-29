# Rspamd Spam Filter Docker Image
FROM ubuntu:22.04

ENV DEBIAN_FRONTEND=noninteractive

# 패키지 설치
RUN apt-get update && apt-get install -y \
    rspamd \
    redis-tools \
    curl \
    && rm -rf /var/lib/apt/lists/*

# 로그 디렉토리 생성
RUN mkdir -p /var/log/rspamd

# 시작 스크립트
COPY docker-entrypoint.sh /usr/local/bin/
RUN chmod +x /usr/local/bin/docker-entrypoint.sh

# 포트 노출
EXPOSE 11332 11333 11334

# 볼륨
VOLUME ["/etc/rspamd", "/var/lib/rspamd"]

ENTRYPOINT ["docker-entrypoint.sh"]
CMD ["rspamd", "-f"]