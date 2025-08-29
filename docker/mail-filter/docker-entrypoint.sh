#!/bin/bash

echo "Starting mail filter..."

# ClamAV 데이터베이스 업데이트 (백그라운드)
echo "Updating ClamAV database..."
freshclam --quiet &

# SpamAssassin 시작
echo "Starting SpamAssassin..."
spamd --daemonize --username filter

# ClamAV 데몬 시작
echo "Starting ClamAV daemon..."
clamd &

# 메인 프로세스 실행
exec "$@"
