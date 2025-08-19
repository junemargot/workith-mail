#!/bin/bash
# emergency_recovery.sh
# Workith Mail Dev 서버 비상 복구 스크립트

set -e

echo "=== Workith Mail 비상 복구 스크립트 시작 ==="
echo "실행 시간: $(date '+%Y-%m-%d %H:%M:%S')"
echo

# 컨테이너 상태 확인
echo "=== 현재 컨테이너 상태 ==="
docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}" || {
    echo "Docker 서비스 시작 중..."
    sudo systemctl start docker
    sleep 5
}

echo

# 중지된 주요 컨테이너 확인 및 재시작
echo "=== 주요 컨테이너 복구 ==="

CONTAINERS=("workith-mail-nginx" "workith-mail-frontend" "workith-mail-backend" "workith-mail-postgres" "workith-mail-redis" "workith-mail-minio")

for container in "${CONTAINERS[@]}"; do
    if ! docker ps --filter "name=${container}" --filter "status=running" | grep -q "${container}"; then
        echo "⚠️  ${container} 복구 중..."
        docker start "${container}" 2>/dev/null || {
            echo "❌ ${container} 시작 실패"
            continue
        }
        echo "✅ ${container} 복구 완료"
    else
        echo "✅ ${container} 정상 실행 중"
    fi
done

echo

# 서비스 안정화 대기
echo "=== 서비스 안정화 대기 (10초) ==="
sleep 10

# 서비스 상태 확인
echo "=== 서비스 응답 확인 ==="

# HTTPS 확인
echo -n "HTTPS (dev.workith.com): "
if curl -s -o /dev/null -w "%{http_code}" --connect-timeout 10 https://dev.workith.com | grep -q "200"; then
    echo "✅ 정상"
else
    echo "❌ 실패"
fi

# Frontend 직접 확인
echo -n "Frontend (localhost:3000): "
if curl -s -o /dev/null -w "%{http_code}" --connect-timeout 5 http://localhost:3000 | grep -q "200"; then
    echo "✅ 정상"
else
    echo "❌ 실패"
fi

# Backend 헬스체크
echo -n "Backend (localhost:8082): "
if curl -s -o /dev/null -w "%{http_code}" --connect-timeout 5 http://localhost:8082/actuator/health | grep -q "200"; then
    echo "✅ 정상"
else
    echo "❌ 실패"
fi

# MinIO 확인
echo -n "MinIO (localhost:9001): "
if curl -s -o /dev/null -w "%{http_code}" --connect-timeout 5 http://localhost:9001 | grep -q "200"; then
    echo "✅ 정상"
else
    echo "❌ 실패"
fi

echo

# 디스크 사용량 확인
echo "=== 시스템 상태 확인 ==="
echo "디스크 사용량:"
df -h / | tail -1 | awk '{print "  Root: " $5 " used (" $3 "/" $2 ")"}'

echo "Docker 디스크 사용량:"
docker system df --format "table {{.Type}}\t{{.TotalCount}}\t{{.Size}}\t{{.Reclaimable}}" 2>/dev/null || echo "  Docker 상태 확인 불가"

echo

# 메모리 사용량 확인
echo "메모리 사용량:"
free -h | awk '/^Mem:/ {print "  Memory: " $3 " used / " $2 " total (" int($3/$2*100) "%)"}'

echo

# 로그 확인 (최근 오류)
echo "=== 최근 시스템 로그 (오류만) ==="
sudo journalctl --since "10 minutes ago" --priority=err --no-pager -n 5 2>/dev/null || echo "시스템 로그 확인 불가"

echo

# ECR 로그인 테스트
echo "=== ECR 접근 확인 ==="
if aws ecr get-login-password --region ap-northeast-2 >/dev/null 2>&1; then
    echo "✅ ECR 접근 정상"
else
    echo "❌ ECR 접근 실패 - AWS 자격 증명 확인 필요"
fi

echo

echo "=== 복구 작업 완료 ==="
echo "완료 시간: $(date '+%Y-%m-%d %H:%M:%S')"
echo

# 결과 요약
echo "=== 상태 요약 ==="
echo "📋 실행 중인 컨테이너:"
docker ps --format "  - {{.Names}} ({{.Status}})" | head -10

echo
echo "🌐 서비스 접속:"
echo "  - HTTPS: https://dev.workith.com"
echo "  - Frontend: http://43.200.102.221:3000"
echo "  - MinIO Console: http://43.200.102.221:9001"
echo "  - Backend Health: http://43.200.102.221:8082/actuator/health"

echo
echo "📞 추가 지원이 필요한 경우:"
echo "  1. Docker 로그 확인: docker logs [container-name]"
echo "  2. 시스템 로그 확인: sudo journalctl -f"
echo "  3. 수동 컨테이너 재시작: docker restart [container-name]"
echo