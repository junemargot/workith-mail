#!/bin/bash
# health_check.sh
# Workith Mail Dev 서버 헬스체크 스크립트

set -e

echo "🏥 Workith Mail 헬스체크 시작"
echo "검사 시간: $(date '+%Y-%m-%d %H:%M:%S')"
echo

# 색상 정의
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# 상태 체크 함수
check_status() {
    local service_name="$1"
    local check_command="$2"
    local expected_code="${3:-200}"
    
    echo -n "  🔍 ${service_name}: "
    
    if result=$(eval "$check_command" 2>/dev/null); then
        if [[ "$result" == "$expected_code" ]] || [[ -z "$expected_code" && -n "$result" ]]; then
            echo -e "${GREEN}✅ 정상${NC}"
            return 0
        else
            echo -e "${YELLOW}⚠️  응답 이상 (${result})${NC}"
            return 1
        fi
    else
        echo -e "${RED}❌ 실패${NC}"
        return 1
    fi
}

# 컨테이너 상태 체크 함수
check_container() {
    local container_name="$1"
    echo -n "  📦 ${container_name}: "
    
    if docker ps --filter "name=${container_name}" --filter "status=running" --format "{{.Names}}" | grep -q "^${container_name}$"; then
        local status=$(docker ps --filter "name=${container_name}" --format "{{.Status}}")
        echo -e "${GREEN}✅ 실행 중${NC} (${status})"
        return 0
    else
        echo -e "${RED}❌ 중지됨${NC}"
        return 1
    fi
}

# 메인 헬스체크 시작
health_issues=0

echo "📦 Docker 컨테이너 상태"
CONTAINERS=("workith-mail-nginx" "workith-mail-frontend" "workith-mail-backend" "workith-mail-postgres" "workith-mail-redis" "workith-mail-minio")

for container in "${CONTAINERS[@]}"; do
    if ! check_container "$container"; then
        ((health_issues++))
    fi
done

echo

echo "🌐 외부 서비스 접근성"
if ! check_status "HTTPS (dev.workith.com)" "curl -s -o /dev/null -w '%{http_code}' --connect-timeout 10 https://dev.workith.com" "200"; then
    ((health_issues++))
fi

if ! check_status "HTTP Redirect" "curl -s -o /dev/null -w '%{http_code}' --connect-timeout 5 http://dev.workith.com" "301"; then
    ((health_issues++))
fi

echo

echo "🔧 내부 서비스 상태"
if ! check_status "Frontend (3000)" "curl -s -o /dev/null -w '%{http_code}' --connect-timeout 5 http://localhost:3000" "200"; then
    ((health_issues++))
fi

if ! check_status "Backend Health (8082)" "curl -s -o /dev/null -w '%{http_code}' --connect-timeout 5 http://localhost:8082/actuator/health" "200"; then
    ((health_issues++))
fi

if ! check_status "MinIO Console (9001)" "curl -s -o /dev/null -w '%{http_code}' --connect-timeout 5 http://localhost:9001" "200"; then
    ((health_issues++))
fi

if ! check_status "PostgreSQL (5432)" "nc -z localhost 5432" ""; then
    ((health_issues++))
fi

if ! check_status "Redis (6379)" "nc -z localhost 6379" ""; then
    ((health_issues++))
fi

echo

echo "🔐 인증 및 권한"
if ! check_status "ECR 접근" "aws ecr get-login-password --region ap-northeast-2 >/dev/null 2>&1 && echo 'ok'" "ok"; then
    ((health_issues++))
fi

# SSL 인증서 확인
echo -n "  🔒 SSL 인증서: "
ssl_expiry=$(echo | openssl s_client -connect dev.workith.com:443 -servername dev.workith.com 2>/dev/null | openssl x509 -noout -enddate 2>/dev/null | cut -d= -f2)
if [[ -n "$ssl_expiry" ]]; then
    expiry_date=$(date -d "$ssl_expiry" +%s 2>/dev/null || date -j -f "%b %d %T %Y %Z" "$ssl_expiry" +%s 2>/dev/null)
    current_date=$(date +%s)
    days_until_expiry=$(( (expiry_date - current_date) / 86400 ))
    
    if [[ $days_until_expiry -gt 30 ]]; then
        echo -e "${GREEN}✅ 정상${NC} (${days_until_expiry}일 남음)"
    elif [[ $days_until_expiry -gt 7 ]]; then
        echo -e "${YELLOW}⚠️  주의${NC} (${days_until_expiry}일 남음)"
        ((health_issues++))
    else
        echo -e "${RED}❌ 긴급${NC} (${days_until_expiry}일 남음)"
        ((health_issues++))
    fi
else
    echo -e "${RED}❌ 확인 불가${NC}"
    ((health_issues++))
fi

echo

echo "💾 시스템 리소스"
# 디스크 사용량
disk_usage=$(df / | tail -1 | awk '{print int($5)}')
echo -n "  💿 디스크 사용량: "
if [[ $disk_usage -lt 80 ]]; then
    echo -e "${GREEN}✅ 정상${NC} (${disk_usage}%)"
elif [[ $disk_usage -lt 90 ]]; then
    echo -e "${YELLOW}⚠️  주의${NC} (${disk_usage}%)"
    ((health_issues++))
else
    echo -e "${RED}❌ 위험${NC} (${disk_usage}%)"
    ((health_issues++))
fi

# 메모리 사용량
memory_usage=$(free | awk '/^Mem:/ {print int($3/$2*100)}')
echo -n "  🧠 메모리 사용량: "
if [[ $memory_usage -lt 80 ]]; then
    echo -e "${GREEN}✅ 정상${NC} (${memory_usage}%)"
elif [[ $memory_usage -lt 90 ]]; then
    echo -e "${YELLOW}⚠️  주의${NC} (${memory_usage}%)"
    ((health_issues++))
else
    echo -e "${RED}❌ 위험${NC} (${memory_usage}%)"
    ((health_issues++))
fi

# Docker 공간 사용량
docker_usage=$(docker system df --format "table {{.Type}}\t{{.Size}}" 2>/dev/null | grep Images | awk '{print $2}' | sed 's/[^0-9.]//g' || echo "0")
echo -n "  🐳 Docker 이미지: "
if [[ -n "$docker_usage" ]] && [[ $(echo "$docker_usage > 5" | bc -l 2>/dev/null || echo 0) -eq 1 ]]; then
    echo -e "${YELLOW}⚠️  정리 권장${NC} (${docker_usage}GB)"
else
    echo -e "${GREEN}✅ 정상${NC}"
fi

echo

# 로그 확인 (최근 에러)
echo "📝 최근 오류 로그 (5분 이내)"
recent_errors=$(sudo journalctl --since "5 minutes ago" --priority=err --no-pager -q 2>/dev/null | wc -l)
if [[ $recent_errors -eq 0 ]]; then
    echo -e "  ${GREEN}✅ 오류 없음${NC}"
else
    echo -e "  ${YELLOW}⚠️  ${recent_errors}개 오류 발견${NC}"
    sudo journalctl --since "5 minutes ago" --priority=err --no-pager -n 3 2>/dev/null | sed 's/^/    /'
    ((health_issues++))
fi

echo

# 결과 요약
echo "📊 헬스체크 결과"
echo "완료 시간: $(date '+%Y-%m-%d %H:%M:%S')"

if [[ $health_issues -eq 0 ]]; then
    echo -e "${GREEN}🎉 모든 시스템이 정상 상태입니다!${NC}"
    exit 0
elif [[ $health_issues -le 3 ]]; then
    echo -e "${YELLOW}⚠️  ${health_issues}개 이슈가 발견되었습니다. 점검이 필요합니다.${NC}"
    exit 1
else
    echo -e "${RED}🚨 ${health_issues}개 심각한 이슈가 발견되었습니다! 즉시 조치가 필요합니다.${NC}"
    echo
    echo "🔧 권장 조치사항:"
    echo "  1. 비상 복구 스크립트 실행: ./scripts/emergency_recovery.sh"
    echo "  2. 개별 컨테이너 재시작: docker restart [container-name]"
    echo "  3. 시스템 로그 확인: sudo journalctl -f"
    exit 2
fi