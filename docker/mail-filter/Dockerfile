FROM alpine:3.18

# Mail Filter - 스팸/바이러스 필터링 서버
LABEL maintainer="Workith Mail Team"
LABEL description="Mail Filter with SpamAssassin and ClamAV for wrkth.in"

# 패키지 설치
RUN apk add --no-cache \
    spamassassin \
    perl \
    perl-mail-spamassassin \
    perl-net-dns \
    perl-netaddr-ip \
    perl-mail-dkim \
    clamav \
    clamav-daemon \
    clamav-libunrar \
    python3 \
    py3-pip \
    postgresql-client \
    openssl \
    ca-certificates \
    tzdata \
    bash \
    supervisor

# Python 패키지 설치 (필터 관리용)
RUN pip3 install --no-cache-dir \
    psycopg2-binary \
    redis \
    pyyaml

# 타임존 설정
ENV TZ=Asia/Seoul
RUN ln -snf /usr/share/zoneinfo/$TZ /etc/localtime && echo $TZ > /etc/timezone

# 사용자 및 그룹 생성 (이미 존재할 수 있으므로 체크)
RUN (getent group filter || addgroup -g 1000 -S filter) && \
    (getent passwd filter || adduser -u 1000 -S filter -G filter) && \
    (getent group clamav || addgroup -g 1001 -S clamav) && \
    (getent passwd clamav || adduser -u 1001 -S clamav -G clamav)

# 디렉토리 생성 및 권한 설정 (한 번에 처리)
RUN mkdir -p \
    /var/lib/spamassassin \
    /var/lib/clamav \
    /var/quarantine \
    /var/log/mail-filter \
    /etc/mail-filter \
    /usr/local/bin/filter-scripts && \
    chown -R filter:filter /var/lib/spamassassin /var/quarantine /var/log/mail-filter && \
    chown -R clamav:clamav /var/lib/clamav

# ClamAV 데이터베이스 초기화는 런타임에 처리하도록 주석 처리
# 빌드 시점에 다운로드하면 이미지 크기가 커짐
# RUN freshclam --quiet

# SpamAssassin 규칙 업데이트 (작은 크기)
RUN sa-update --no-gpg || true

# 필터링 스크립트
COPY scripts/filter-mail.py /usr/local/bin/
COPY scripts/quarantine-manager.py /usr/local/bin/
COPY scripts/learn-spam.py /usr/local/bin/
RUN chmod +x /usr/local/bin/*.py

# 설정 파일
COPY config/spamassassin.conf /etc/mail/spamassassin/local.cf
COPY config/clamav.conf /etc/clamav/clamd.conf
COPY config/filter.yaml /etc/mail-filter/filter.yaml

# Supervisor 설정
COPY supervisord.conf /etc/supervisor/conf.d/supervisord.conf

# 엔트리포인트 스크립트
COPY docker-entrypoint.sh /usr/local/bin/
RUN chmod +x /usr/local/bin/docker-entrypoint.sh

# 권한 설정은 이미 디렉토리 생성 시 처리했으므로 제거

# 볼륨 설정
VOLUME ["/var/quarantine", "/var/log/mail-filter", "/etc/mail-filter/custom"]

# 포트 노출
EXPOSE 10025 10026

# 헬스체크
HEALTHCHECK --interval=30s --timeout=3s --start-period=60s \
    CMD pgrep spamd && pgrep clamd || exit 1

ENTRYPOINT ["/usr/local/bin/docker-entrypoint.sh"]
CMD ["/usr/bin/supervisord", "-c", "/etc/supervisor/conf.d/supervisord.conf"]