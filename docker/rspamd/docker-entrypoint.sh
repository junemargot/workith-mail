#!/bin/bash
set -e

MAIL_DOMAIN=${MAIL_DOMAIN:-wrkth.in}
REDIS_HOST=${REDIS_HOST:-redis}
REDIS_PORT=${REDIS_PORT:-6379}

# Rspamd 메인 설정
cat > /etc/rspamd/local.d/worker-normal.inc <<EOF
# Normal worker settings
bind_socket = "*:11333";
type = "normal";
task_timeout = 15s;
max_tasks = 1000;
EOF

cat > /etc/rspamd/local.d/worker-controller.inc <<EOF
# Controller worker (웹 UI 및 API)
bind_socket = "*:11334";
type = "controller";
password = "\$2\$kt7nw4qmexgtdcwqo3smwj5zdq8a8hng9a8wnzm5gzxkfn7fmw1sy"; # rspamd_password
secure_ip = "127.0.0.1";
secure_ip = "172.0.0.0/8";
secure_ip = "::1";
static_dir = "\${WWWDIR}";
EOF

cat > /etc/rspamd/local.d/worker-proxy.inc <<EOF
# Proxy worker (Postfix milter)
bind_socket = "*:11332";
type = "rspamd_proxy";
milter = yes;
timeout = 120s;
upstream "local" {
  default = yes;
  self_scan = yes;
}
EOF

# Redis 설정
cat > /etc/rspamd/local.d/redis.conf <<EOF
# Redis settings
servers = "${REDIS_HOST}:${REDIS_PORT}";

# 학습 데이터 저장을 위한 Redis 설정
write_servers = "${REDIS_HOST}:${REDIS_PORT}";
read_servers = "${REDIS_HOST}:${REDIS_PORT}";

# 데이터베이스 번호 분리
bayes_spam_db = 1;
bayes_ham_db = 2;
statistical_db = 3;
fuzzy_db = 4;
rate_limit_db = 5;
history_db = 6;
EOF

# ClamAV 설정
cat > /etc/rspamd/local.d/antivirus.conf <<EOF
# ClamAV 설정
clamav {
  servers = "clamav:3310";
  scan_mime_parts = true;
  scan_text_mime = false;
  scan_image_mime = false;
  max_size = 20971520; # 20MB
  timeout = 60s;
  retransmits = 2;
  cache_expire = 3600; # 1시간
  
  # 결과 처리
  symbol = "CLAM_VIRUS";
  type = "clamav";
  patterns {
    # 발견된 바이러스명을 심볼로 사용
    CLAM_VIRUS = "^Eicar.*"; # Eicar 테스트 바이러스
    CLAM_VIRUS_FOUND = "^.*";
  }
  
  # 로그 설정
  log_clean = true;
  log_infected = true;
}
EOF

# DKIM 설정 (검증용)
cat > /etc/rspamd/local.d/dkim_signing.conf <<EOF
# DKIM 서명 설정
path = "/etc/rspamd/dkim/\$domain.\$selector.key";
selector = "default";
allow_username_mismatch = true;

# 도메인별 설정
domain {
  ${MAIL_DOMAIN} {
    path = "/etc/rspamd/dkim/${MAIL_DOMAIN}.default.key";
    selector = "default";
  }
}

# 서명 조건
sign_condition = "return function(task) 
  local user = task:get_user()
  local from = task:get_from()
  
  if user and from then
    local from_domain = from[1].domain:lower()
    if from_domain == '${MAIL_DOMAIN}' then
      return {
        key = '/etc/rspamd/dkim/${MAIL_DOMAIN}.default.key',
        domain = '${MAIL_DOMAIN}',
        selector = 'default'
      }
    end
  end
  
  return false
end";
EOF

# 스팸 점수 조정
cat > /etc/rspamd/local.d/metrics.conf <<EOF
# 메트릭 설정
metric "default" {
  actions {
    reject = 15;
    add_header = 6;
    greylist = 4;
  }
  
  # 한국어 메일 최적화
  group "korean" {
    symbol "KOREAN_CHARSET" {
      score = -0.5; # 한국어 문자셋 보너스
    }
    symbol "KOREAN_DOMAIN" {
      score = -1.0; # 한국 도메인 보너스 (.kr, .co.kr 등)
    }
  }
}
EOF

# 신경망 설정 (스팸 학습)
cat > /etc/rspamd/local.d/neural.conf <<EOF
# 신경망 기반 스팸 필터링
neural {
  train {
    max_train = 10000;
    max_iterations = 1000;
    learning_rate = 0.01;
    spam_score = 8;
    ham_score = -2;
  }
  
  ann_expire = 2592000; # 30일
  watch_interval = 60;  # 1분마다 체크
}
EOF

# URL 차단 설정
cat > /etc/rspamd/local.d/url_tags.conf <<EOF
# URL 태그 및 차단 설정
tags = {
  "phishing" = 10.0;
  "malware" = 12.0;
  "spam" = 5.0;
  "pua" = 3.0;
}

# 위험 URL 패턴
patterns = [
  {
    pattern = "bit\\.ly";
    score = 2.0;
    description = "단축 URL 의심";
  },
  {
    pattern = "tinyurl\\.com";
    score = 2.0; 
    description = "단축 URL 의심";
  },
  {
    pattern = "\\.tk$";
    score = 3.0;
    description = "무료 도메인 사용";
  }
];
EOF

# 화이트리스트 설정
cat > /etc/rspamd/local.d/whitelist.conf <<EOF
# 화이트리스트 설정
rules {
  "WHITELIST_WORKITH" {
    type = "from";
    map = "/etc/rspamd/maps/whitelist_from.map";
    score = -10.0;
    description = "Workith 도메인 화이트리스트";
    one_shot = yes;
  }
}
EOF

# 화이트리스트 맵 생성
mkdir -p /etc/rspamd/maps
cat > /etc/rspamd/maps/whitelist_from.map <<EOF
# From 주소 화이트리스트
admin@${MAIL_DOMAIN}
noreply@${MAIL_DOMAIN}
system@${MAIL_DOMAIN}

# 신뢰할 수 있는 외부 도메인
@gmail.com
@naver.com
@daum.net
@hanmail.net
@outlook.com
@yahoo.com
EOF

# 블랙리스트 맵
cat > /etc/rspamd/maps/blacklist_from.map <<EOF
# From 주소 블랙리스트 (예제)
@spam.com
@scam.org
@phishing.net
EOF

# 한국어 특화 룰
cat > /etc/rspamd/local.d/korean_rules.conf <<EOF
# 한국어 메일 특화 규칙
korean_rules {
  # 한국어 문자 보너스
  korean_charset {
    type = "content";
    pattern = "[가-힣]+";
    score = -0.5;
    description = "한국어 문자 포함";
  }
  
  # 한국 도메인 보너스
  korean_domain {
    type = "from"; 
    pattern = "\\.kr$|\\.co\\.kr$";
    score = -1.0;
    description = "한국 도메인 발송";
  }
  
  # 스팸 키워드 탐지
  spam_keywords {
    type = "content";
    pattern = "대출|카지노|성인|파격할인";
    score = 5.0;
    description = "스팸 키워드 탐지";
  }
}
EOF

# 로깅 설정
cat > /etc/rspamd/local.d/logging.inc <<EOF
# 로깅 설정
type = "file";
filename = "/var/log/rspamd/rspamd.log";
level = "info";

# 웹UI 로그
systemd = false;
log_buffer = 1024;

# 디버깅용 (필요시 활성화)
debug_modules = [];
EOF

# 통계 설정
cat > /etc/rspamd/local.d/classifier-bayes.conf <<EOF
# 베이지안 분류기 설정
autolearn = true;
backend = "redis";

# 학습 임계값
min_learns_spam = 200;
min_learns_ham = 200;
min_tokens = 11;
max_tokens = 150000;

# 만료 시간
expire = 8640000; # 100일

# 토큰 가중치
spam_multiplier = 2.0;
ham_multiplier = 1.0;
EOF

# 권한 설정
chown -R rspamd:rspamd /var/lib/rspamd
chown -R rspamd:rspamd /var/log/rspamd
chmod 755 /etc/rspamd/local.d

# Redis 연결 테스트
echo "Testing Redis connection..."
until redis-cli -h $REDIS_HOST -p $REDIS_PORT ping; do
  echo "Waiting for Redis..."
  sleep 2
done

echo "Starting Rspamd..."
exec "$@"