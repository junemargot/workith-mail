# 사내 메일 시스템 인프라 구성서

## 1. 개요

### 1.1 문서 목적

본 문서는 사내 메일 시스템을 위한 인프라 구성 및 운영 방안을 정의합니다.

### 1.2 인프라 요구사항

- **사용자 규모**: 10,000명 동시 지원
- **가용성**: 99.9% (연간 다운타임 8.76시간 이하)
- **성능**: 웹 응답시간 2초 이내, 메일 처리량 시간당 100,000건
- **확장성**: 수평/수직 확장 가능한 아키텍처
- **보안**: 다층 보안 구조 및 네트워크 분리
- **복구**: RTO 4시간, RPO 1시간

### 1.3 환경 구성

- **개발환경**: 개발 및 단위 테스트용
- **테스트환경**: 통합 테스트 및 성능 테스트용
- **스테이징환경**: 운영 배포 전 최종 검증용
- **운영환경**: 실제 서비스 운영용

## 2. 물리적 인프라 구성

### 2.1 데이터센터 구성

```
┌─────────────────────────────────────────────────────────────────┐
│                    Primary Data Center                          │
│                  (Seoul - Main Site)                           │
├─────────────────────────────────────────────────────────────────┤
│  Rack 1: Web/App Servers                                       │
│  Rack 2: Database Servers                                      │
│  Rack 3: Storage Systems                                       │
│  Rack 4: Network & Security                                    │
│  Rack 5: Monitoring & Management                               │
└─────────────────────────────────────────────────────────────────┘
                             │
                    (Fiber Optic 10Gbps)
                             │
┌─────────────────────────────────────────────────────────────────┐
│                  Secondary Data Center                          │
│                (Busan - DR Site)                               │
├─────────────────────────────────────────────────────────────────┤
│  Rack 1: Web/App Servers (Standby)                            │
│  Rack 2: Database Servers (Replica)                           │
│  Rack 3: Storage Systems (Backup)                             │
│  Rack 4: Network & Security                                   │
└─────────────────────────────────────────────────────────────────┘
```

### 2.2 서버 하드웨어 사양

#### 2.2.1 웹/애플리케이션 서버 (6대)

| 구분         | 사양                                   | 수량 |
| ------------ | -------------------------------------- | ---- |
| **CPU**      | Intel Xeon Gold 6248R (3.0GHz, 24Core) | 2개  |
| **메모리**   | 128GB DDR4-3200 ECC                    | -    |
| **스토리지** | 1TB NVMe SSD (OS) + 2TB NVMe SSD (App) | -    |
| **네트워크** | 10GbE NIC x 2 (본딩)                   | -    |
| **전원**     | 이중화 PSU (800W)                      | -    |
| **용도**     | Spring Boot 애플리케이션, API Gateway  | -    |

#### 2.2.2 데이터베이스 서버 (4대)

| 구분         | 사양                                       | 수량 |
| ------------ | ------------------------------------------ | ---- |
| **CPU**      | Intel Xeon Platinum 8352Y (2.2GHz, 32Core) | 2개  |
| **메모리**   | 256GB DDR4-3200 ECC                        | -    |
| **스토리지** | 500GB NVMe SSD (OS) + 4TB NVMe SSD (DB)    | -    |
| **네트워크** | 10GbE NIC x 2 (본딩)                       | -    |
| **전원**     | 이중화 PSU (1200W)                         | -    |
| **용도**     | PostgreSQL Primary/Replica                 | -    |

#### 2.2.3 메일 서버 (4대)

| 구분         | 사양                                      | 수량 |
| ------------ | ----------------------------------------- | ---- |
| **CPU**      | Intel Xeon Gold 6248R (3.0GHz, 24Core)    | 2개  |
| **메모리**   | 64GB DDR4-3200 ECC                        | -    |
| **스토리지** | 500GB NVMe SSD (OS) + 8TB SATA SSD (Mail) | -    |
| **네트워크** | 10GbE NIC x 2 (본딩)                      | -    |
| **전원**     | 이중화 PSU (800W)                         | -    |
| **용도**     | Postfix, Dovecot, Kafka                   | -    |

#### 2.2.4 스토리지 서버 (MinIO Cluster, 6대)

| 구분         | 사양                                    | 수량 |
| ------------ | --------------------------------------- | ---- |
| **CPU**      | Intel Xeon Silver 4314 (2.4GHz, 16Core) | 1개  |
| **메모리**   | 64GB DDR4-3200 ECC                      | -    |
| **스토리지** | 500GB NVMe SSD (OS) + 24TB HDD x 12     | -    |
| **네트워크** | 10GbE NIC x 2 (본딩)                    | -    |
| **전원**     | 이중화 PSU (800W)                       | -    |
| **용도**     | 첨부파일 저장, 백업 데이터              | -    |

## 3. 네트워크 아키텍처

### 3.1 네트워크 토폴로지

```
                    인터넷
                      │
              ┌───────────────┐
              │   Border      │
              │   Router      │
              │  (BGP/OSPF)   │
              └───────────────┘
                      │
              ┌───────────────┐
              │   Firewall    │
              │   (pfSense)   │
              │   Cluster     │
              └───────────────┘
                      │
        ┌─────────────┼─────────────┐
        │             │             │
   ┌─────────┐ ┌─────────────┐ ┌─────────┐
   │   DMZ   │ │   Internal  │ │  Admin  │
   │Network  │ │   Network   │ │ Network │
   └─────────┘ └─────────────┘ └─────────┘
192.168.1.0/24  10.0.0.0/16   172.16.0.0/24
```

### 3.2 VLAN 구성

| VLAN ID | 네트워크       | 용도                     | 게이트웨이  |
| ------- | -------------- | ------------------------ | ----------- |
| 10      | 192.168.1.0/24 | DMZ (웹서버, 로드밸런서) | 192.168.1.1 |
| 20      | 10.0.1.0/24    | Web/App Servers          | 10.0.1.1    |
| 30      | 10.0.2.0/24    | Database Servers         | 10.0.2.1    |
| 40      | 10.0.3.0/24    | Mail Servers             | 10.0.3.1    |
| 50      | 10.0.4.0/24    | Storage Servers          | 10.0.4.1    |
| 60      | 10.0.5.0/24    | Monitoring Systems       | 10.0.5.1    |
| 99      | 172.16.0.0/24  | Management Network       | 172.16.0.1  |

### 3.3 방화벽 정책

#### 3.3.1 인바운드 규칙

```
# 외부에서 DMZ로
ALLOW tcp/443 from any to DMZ_WEB_SERVERS
ALLOW tcp/80 from any to DMZ_WEB_SERVERS (redirect to 443)
ALLOW tcp/25 from any to DMZ_MAIL_SERVERS
ALLOW tcp/587 from any to DMZ_MAIL_SERVERS (SMTP submission)
ALLOW tcp/993 from any to DMZ_MAIL_SERVERS (IMAPS)
ALLOW tcp/995 from any to DMZ_MAIL_SERVERS (POP3S)

# DMZ에서 Internal로
ALLOW tcp/8080 from DMZ_WEB_SERVERS to APP_SERVERS
ALLOW tcp/5432 from APP_SERVERS to DB_SERVERS
ALLOW tcp/9092 from APP_SERVERS to KAFKA_SERVERS
ALLOW tcp/9000 from APP_SERVERS to MINIO_SERVERS

# Management Network
ALLOW tcp/22 from ADMIN_NETWORK to any
ALLOW tcp/5601 from ADMIN_NETWORK to MONITORING (Kibana)
ALLOW tcp/3000 from ADMIN_NETWORK to MONITORING (Grafana)
```

#### 3.3.2 아웃바운드 규칙

```
# 기본 서비스
ALLOW tcp/53 from any to DNS_SERVERS
ALLOW tcp/123 from any to NTP_SERVERS
ALLOW tcp/443 from any to any (HTTPS)

# 메일 발송
ALLOW tcp/25 from MAIL_SERVERS to any
ALLOW tcp/587 from MAIL_SERVERS to any

# 업데이트 및 패키지 관리
ALLOW tcp/80,443 from SERVERS to PACKAGE_REPOS
```

## 4. 컨테이너 인프라 (Kubernetes)

### 4.1 클러스터 구성

```
┌─────────────────────────────────────────────────────────────────┐
│                   Kubernetes Cluster                            │
├─────────────────────────────────────────────────────────────────┤
│  Master Nodes (3대)                                            │
│  ├─ k8s-master-01 (10.0.1.10)                                 │
│  ├─ k8s-master-02 (10.0.1.11)                                 │
│  └─ k8s-master-03 (10.0.1.12)                                 │
│                                                                 │
│  Worker Nodes (6대)                                            │
│  ├─ k8s-worker-01 (10.0.1.20) - App Workloads                │
│  ├─ k8s-worker-02 (10.0.1.21) - App Workloads                │
│  ├─ k8s-worker-03 (10.0.1.22) - App Workloads                │
│  ├─ k8s-worker-04 (10.0.1.23) - Data Workloads               │
│  ├─ k8s-worker-05 (10.0.1.24) - Data Workloads               │
│  └─ k8s-worker-06 (10.0.1.25) - Monitoring Workloads         │
└─────────────────────────────────────────────────────────────────┘
```

### 4.2 Kubernetes 설정

#### 4.2.1 클러스터 초기화

```bash
# kubeadm을 사용한 클러스터 초기화
kubeadm init --pod-network-cidr=10.244.0.0/16 \
  --service-cidr=10.96.0.0/12 \
  --apiserver-advertise-address=10.0.1.10 \
  --control-plane-endpoint=k8s-api.company.com

# CNI 플러그인 설치 (Flannel)
kubectl apply -f https://raw.githubusercontent.com/flannel-io/flannel/master/Documentation/kube-flannel.yml

# Ingress Controller 설치 (NGINX)
kubectl apply -f https://raw.githubusercontent.com/kubernetes/ingress-nginx/controller-v1.8.1/deploy/static/provider/cloud/deploy.yaml
```

#### 4.2.2 네임스페이스 구성

```yaml
apiVersion: v1
kind: Namespace
metadata:
  name: mail-system
  labels:
    name: mail-system
    environment: production
---
apiVersion: v1
kind: Namespace
metadata:
  name: monitoring
  labels:
    name: monitoring
---
apiVersion: v1
kind: Namespace
metadata:
  name: ingress-nginx
  labels:
    name: ingress-nginx
```

#### 4.2.3 스토리지 클래스 설정

```yaml
apiVersion: storage.k8s.io/v1
kind: StorageClass
metadata:
  name: fast-ssd
  annotations:
    storageclass.kubernetes.io/is-default-class: "true"
provisioner: kubernetes.io/no-provisioner
parameters:
  type: pd-ssd
  fstype: ext4
volumeBindingMode: WaitForFirstConsumer
allowVolumeExpansion: true
---
apiVersion: storage.k8s.io/v1
kind: StorageClass
metadata:
  name: slow-hdd
provisioner: kubernetes.io/no-provisioner
parameters:
  type: pd-standard
  fstype: ext4
volumeBindingMode: WaitForFirstConsumer
allowVolumeExpansion: true
```

## 5. 로드 밸런싱

### 5.1 HAProxy 구성

#### 5.1.1 HAProxy 설정 파일

```bash
# /etc/haproxy/haproxy.cfg
global
    daemon
    maxconn 4096
    user haproxy
    group haproxy

defaults
    mode http
    timeout connect 5000ms
    timeout client 50000ms
    timeout server 50000ms
    option httplog
    option dontlognull

# 웹 트래픽 로드 밸런싱
frontend web_frontend
    bind *:80
    bind *:443 ssl crt /etc/ssl/certs/mail.company.com.pem
    redirect scheme https if !{ ssl_fc }
    default_backend web_servers

backend web_servers
    balance roundrobin
    option httpchk GET /health
    server web1 10.0.1.20:8080 check
    server web2 10.0.1.21:8080 check
    server web3 10.0.1.22:8080 check

# API 트래픽 로드 밸런싱
frontend api_frontend
    bind *:8443 ssl crt /etc/ssl/certs/mail.company.com.pem
    default_backend api_servers

backend api_servers
    balance leastconn
    option httpchk GET /api/v1/health
    server api1 10.0.1.20:8080 check
    server api2 10.0.1.21:8080 check
    server api3 10.0.1.22:8080 check

# SMTP 로드 밸런싱
frontend smtp_frontend
    mode tcp
    bind *:25
    bind *:587
    default_backend smtp_servers

backend smtp_servers
    mode tcp
    balance source
    server smtp1 10.0.3.20:25 check
    server smtp2 10.0.3.21:25 check

# IMAP/POP3 로드 밸런싱
frontend mail_frontend
    mode tcp
    bind *:993
    bind *:995
    default_backend mail_servers

backend mail_servers
    mode tcp
    balance source
    server mail1 10.0.3.20:993 check
    server mail2 10.0.3.21:993 check
```

### 5.2 Kubernetes Ingress

#### 5.2.1 Ingress 설정

```yaml
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: mail-system-ingress
  namespace: mail-system
  annotations:
    kubernetes.io/ingress.class: "nginx"
    nginx.ingress.kubernetes.io/rewrite-target: /
    nginx.ingress.kubernetes.io/ssl-redirect: "true"
    nginx.ingress.kubernetes.io/rate-limit: "100"
    nginx.ingress.kubernetes.io/rate-limit-window: "1m"
spec:
  tls:
    - hosts:
        - mail.company.com
        - api-mail.company.com
      secretName: mail-tls-secret
  rules:
    - host: mail.company.com
      http:
        paths:
          - path: /
            pathType: Prefix
            backend:
              service:
                name: mail-web-service
                port:
                  number: 80
    - host: api-mail.company.com
      http:
        paths:
          - path: /api
            pathType: Prefix
            backend:
              service:
                name: mail-api-service
                port:
                  number: 8080
```

## 6. 데이터베이스 인프라

### 6.1 PostgreSQL 클러스터 구성

#### 6.1.1 Primary-Replica 구조

```
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│   Primary DB    │───▶│   Replica 1     │    │   Replica 2     │
│  (10.0.2.10)    │    │  (10.0.2.11)    │    │  (10.0.2.12)    │
│                 │    │                 │    │                 │
│ • Read/Write    │    │ • Read Only     │    │ • Read Only     │
│ • Auto Failover │    │ • Backup Source │    │ • Analytics     │
└─────────────────┘    └─────────────────┘    └─────────────────┘
```

#### 6.1.2 PostgreSQL 설정

```bash
# postgresql.conf (Primary)
listen_addresses = '*'
port = 5432
max_connections = 200
shared_buffers = 32GB
effective_cache_size = 96GB
maintenance_work_mem = 2GB
checkpoint_completion_target = 0.9
wal_level = replica
max_wal_senders = 3
max_replication_slots = 3
archive_mode = on
archive_command = 'cp %p /var/lib/postgresql/wal_archive/%f'

# pg_hba.conf
host replication replicator 10.0.2.0/24 md5
host all mail_user 10.0.1.0/24 md5
host all mail_user 10.0.3.0/24 md5
```

#### 6.1.3 자동 장애복구 (Patroni)

```yaml
# patroni.yml
scope: postgres-cluster
name: postgres-01
namespace: /service/

restapi:
  listen: 10.0.2.10:8008
  connect_address: 10.0.2.10:8008

etcd:
  hosts: 10.0.5.10:2379,10.0.5.11:2379,10.0.5.12:2379

bootstrap:
  dcs:
    ttl: 30
    loop_wait: 10
    retry_timeout: 30
    maximum_lag_on_failover: 1048576
    postgresql:
      use_pg_rewind: true
      parameters:
        max_connections: 200
        shared_buffers: 32GB
        effective_cache_size: 96GB

postgresql:
  listen: 10.0.2.10:5432
  connect_address: 10.0.2.10:5432
  data_dir: /var/lib/postgresql/data
  authentication:
    replication:
      username: replicator
      password: replica_password
    superuser:
      username: postgres
      password: postgres_password
```

### 6.2 Redis 클러스터

#### 6.2.1 Redis Cluster 구성

```bash
# Redis 노드 구성 (6개 노드: 3 Master + 3 Slave)
redis-server --port 7000 --cluster-enabled yes --cluster-config-file nodes-7000.conf
redis-server --port 7001 --cluster-enabled yes --cluster-config-file nodes-7001.conf
redis-server --port 7002 --cluster-enabled yes --cluster-config-file nodes-7002.conf
redis-server --port 7003 --cluster-enabled yes --cluster-config-file nodes-7003.conf
redis-server --port 7004 --cluster-enabled yes --cluster-config-file nodes-7004.conf
redis-server --port 7005 --cluster-enabled yes --cluster-config-file nodes-7005.conf

# 클러스터 생성
redis-cli --cluster create \
  10.0.1.30:7000 10.0.1.30:7001 10.0.1.30:7002 \
  10.0.1.31:7000 10.0.1.31:7001 10.0.1.31:7002 \
  --cluster-replicas 1
```

## 7. 스토리지 인프라

### 7.1 MinIO 클러스터

#### 7.1.1 MinIO 분산 구성

```bash
# MinIO 서버 시작 (6노드 분산 구성)
minio server \
  http://minio{1...6}.company.com/data{1...4} \
  --console-address ":9001"

# 환경 변수 설정
export MINIO_ROOT_USER=admin
export MINIO_ROOT_PASSWORD=admin_password
export MINIO_BROWSER=on
export MINIO_PROMETHEUS_AUTH_TYPE=public
```

#### 7.1.2 버킷 정책 설정

```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Principal": {
        "AWS": ["arn:aws:iam:::user/mail-system"]
      },
      "Action": ["s3:GetObject", "s3:PutObject", "s3:DeleteObject"],
      "Resource": ["arn:aws:s3:::mail-attachments/*"]
    },
    {
      "Effect": "Allow",
      "Principal": {
        "AWS": ["arn:aws:iam:::user/backup-system"]
      },
      "Action": ["s3:GetObject", "s3:PutObject"],
      "Resource": ["arn:aws:s3:::mail-backups/*"]
    }
  ]
}
```

### 7.2 NFS 스토리지

#### 7.2.1 NFS 서버 설정

```bash
# /etc/exports
/nfs/mail-data 10.0.0.0/16(rw,sync,no_subtree_check)
/nfs/backups 10.0.0.0/16(ro,sync,no_subtree_check)

# NFS 서비스 시작
systemctl start nfs-kernel-server
systemctl enable nfs-kernel-server
```

## 8. 모니터링 인프라

### 8.1 Prometheus + Grafana

#### 8.1.1 Prometheus 설정

```yaml
# prometheus.yml
global:
  scrape_interval: 15s
  evaluation_interval: 15s

rule_files:
  - "alert_rules.yml"

alerting:
  alertmanagers:
    - static_configs:
        - targets:
            - alertmanager:9093

scrape_configs:
  - job_name: "prometheus"
    static_configs:
      - targets: ["localhost:9090"]

  - job_name: "kubernetes-nodes"
    kubernetes_sd_configs:
      - role: node
    relabel_configs:
      - source_labels: [__address__]
        regex: "(.*):10250"
        target_label: __address__
        replacement: "${1}:9100"

  - job_name: "kubernetes-pods"
    kubernetes_sd_configs:
      - role: pod
    relabel_configs:
      - source_labels: [__meta_kubernetes_pod_annotation_prometheus_io_scrape]
        action: keep
        regex: true

  - job_name: "mail-services"
    static_configs:
      - targets:
          - "mail-api:8080"
          - "mail-web:8080"
          - "postfix-exporter:9154"
          - "dovecot-exporter:9166"
```

#### 8.1.2 AlertManager 설정

```yaml
# alertmanager.yml
global:
  smtp_smarthost: "smtp.company.com:587"
  smtp_from: "alerts@company.com"

route:
  group_by: ["alertname"]
  group_wait: 10s
  group_interval: 10s
  repeat_interval: 1h
  receiver: "web.hook"

receivers:
  - name: "web.hook"
    email_configs:
      - to: "admin@company.com"
        subject: "[ALERT] {{ .GroupLabels.alertname }}"
        body: |
          {{ range .Alerts }}
          Alert: {{ .Annotations.summary }}
          Description: {{ .Annotations.description }}
          Instance: {{ .Labels.instance }}
          {{ end }}
    slack_configs:
      - api_url: "https://hooks.slack.com/services/WEBHOOK_URL"
        channel: "#alerts"
        title: "[ALERT] {{ .GroupLabels.alertname }}"
        text: |
          {{ range .Alerts }}
          {{ .Annotations.description }}
          {{ end }}
```

### 8.2 ELK Stack

#### 8.2.1 Elasticsearch 클러스터

```yaml
# elasticsearch.yml
cluster.name: mail-logging
node.name: es-master-01
node.roles: [master, data, ingest]
network.host: 10.0.5.20
discovery.seed_hosts: ["10.0.5.20", "10.0.5.21", "10.0.5.22"]
cluster.initial_master_nodes: ["es-master-01", "es-master-02", "es-master-03"]

# JVM 설정
-Xms16g
-Xmx16g
```

#### 8.2.2 Logstash 설정

```ruby
# logstash.conf
input {
  beats {
    port => 5044
  }

  syslog {
    port => 5514
    type => "syslog"
  }
}

filter {
  if [type] == "mail-application" {
    grok {
      match => { "message" => "%{TIMESTAMP_ISO8601:timestamp} %{LOGLEVEL:level} %{JAVACLASS:class} - %{GREEDYDATA:log_message}" }
    }

    date {
      match => [ "timestamp", "yyyy-MM-dd HH:mm:ss.SSS" ]
    }
  }

  if [type] == "postfix" {
    grok {
      match => { "message" => "%{POSTFIX}" }
    }
  }
}

output {
  elasticsearch {
    hosts => ["10.0.5.20:9200", "10.0.5.21:9200", "10.0.5.22:9200"]
    index => "mail-logs-%{+YYYY.MM.dd}"
  }
}
```

## 9. 백업 및 복구 인프라

### 9.1 백업 전략

#### 9.1.1 데이터베이스 백업

```bash
#!/bin/bash
# 데이터베이스 백업 스크립트

BACKUP_DIR="/backup/database"
DATE=$(date +%Y%m%d_%H%M%S)
DB_NAME="mail_system_db"

# 전체 백업 (매일 수행)
pg_dump -h 10.0.2.10 -U backup_user -d $DB_NAME \
  -Fc -f "${BACKUP_DIR}/full_backup_${DATE}.dump"

# WAL 아카이빙 백업 (실시간)
rsync -av /var/lib/postgresql/wal_archive/ \
  /backup/wal_archive/

# 백업 검증
pg_restore -l "${BACKUP_DIR}/full_backup_${DATE}.dump" > /dev/null

if [ $? -eq 0 ]; then
    echo "백업 성공: ${BACKUP_DIR}/full_backup_${DATE}.dump"
else
    echo "백업 실패" | mail -s "DB Backup Failed" admin@company.com
fi

# 오래된 백업 파일 삭제 (30일 이상)
find $BACKUP_DIR -name "*.dump" -mtime +30 -delete
```

#### 9.1.2 파일 시스템 백업

```bash
#!/bin/bash
# MinIO 백업 스크립트

MINIO_ALIAS="local"
BACKUP_BUCKET="backup-storage"
DATE=$(date +%Y%m%d)

# MinIO 클라이언트 설정
mc alias set $MINIO_ALIAS http://minio.company.com admin admin_password

# 버킷별 백업
for bucket in mail-attachments mail-archives; do
    mc mirror $MINIO_ALIAS/$bucket $MINIO_ALIAS/$BACKUP_BUCKET/$bucket-$DATE
done

# 백업 압축
tar -czf /backup/minio_backup_${DATE}.tar.gz /backup/minio/$DATE/
```

### 9.2 재해복구 절차

#### 9.2.1 데이터베이스 복구

```bash
#!/bin/bash
# 데이터베이스 복구 스크립트

BACKUP_FILE=$1
RECOVERY_TARGET_TIME=$2

if [ -z "$BACKUP_FILE" ]; then
    echo "사용법: $0 <백업파일> [복구시점]"
    exit 1
fi

# 데이터베이스 서비스 중지
systemctl stop postgresql

# 데이터 디렉토리 백업
mv /var/lib/postgresql/data /var/lib/postgresql/data.backup

# 백업에서 복구
pg_restore -C -d postgres $BACKUP_FILE

if [ ! -z "$RECOVERY_TARGET_TIME" ]; then
    # 특정 시점 복구 설정
    echo "recovery_target_time = '$RECOVERY_TARGET_TIME'" >> /var/lib/postgresql/data/postgresql.conf
    echo "recovery_target_action = 'promote'" >> /var/lib/postgresql/data/postgresql.conf
    touch /var/lib/postgresql/data/recovery.signal
fi

# 서비스 시작
systemctl start postgresql
```

## 10. 보안 인프라

### 10.1 방화벽 구성 (pfSense)

#### 10.1.1 인터페이스 설정

```
WAN: 공인 IP (인터넷 연결)
LAN: 10.0.0.1/16 (내부 네트워크)
DMZ: 192.168.1.1/24 (DMZ 네트워크)
MGMT: 172.16.0.1/24 (관리 네트워크)
```

#### 10.1.2 NAT 규칙

```
# 웹 서비스 포트 포워딩
WAN:443 → DMZ_LB:443
WAN:80 → DMZ_LB:80
WAN:25 → DMZ_MAIL:25
WAN:587 → DMZ_MAIL:587
WAN:993 → DMZ_MAIL:993
WAN:995 → DMZ_MAIL:995
```

### 10.2 IDS/IPS (Suricata)

#### 10.2.1 Suricata 설정

```yaml
# suricata.yaml
vars:
  HOME_NET: "[10.0.0.0/16,192.168.1.0/24,172.16.0.0/24]"
  EXTERNAL_NET: "!$HOME_NET"
  HTTP_SERVERS: "$HOME_NET"
  SMTP_SERVERS: "$HOME_NET"
  SQL_SERVERS: "$HOME_NET"

default-log-dir: /var/log/suricata/

outputs:
  - eve-log:
      enabled: yes
      filetype: regular
      filename: eve.json
      types:
        - alert
        - http
        - dns
        - tls
        - smtp

app-layer:
  protocols:
    smtp:
      enabled: yes
    http:
      enabled: yes
    tls:
      enabled: yes
      detection-ports:
        dp: 443
```

#### 10.2.2 사용자 정의 규칙

```bash
# /etc/suricata/rules/local.rules

# 메일 서버 보호
alert smtp any any -> $HOME_NET 25 (msg:"Possible SMTP Spam"; content:"viagra"; nocase; sid:1000001; rev:1;)
alert smtp any any -> $HOME_NET 25 (msg:"Suspicious attachment extension"; content:".exe"; nocase; sid:1000002; rev:1;)

# 웹 애플리케이션 보호
alert http any any -> $HOME_NET any (msg:"SQL Injection attempt"; content:"union select"; nocase; sid:1000003; rev:1;)
alert http any any -> $HOME_NET any (msg:"XSS attempt"; content:"<script"; nocase; sid:1000004; rev:1;)

# 비정상적인 트래픽 탐지
alert tcp any any -> $HOME_NET any (msg:"High connection rate"; threshold: type both, track by_src, count 100, seconds 10; sid:1000005; rev:1;)
```

## 11. 성능 최적화

### 11.1 네트워크 최적화

#### 11.1.1 네트워크 튜닝

```bash
# /etc/sysctl.conf
net.core.rmem_max = 16777216
net.core.wmem_max = 16777216
net.ipv4.tcp_rmem = 4096 87380 16777216
net.ipv4.tcp_wmem = 4096 65536 16777216
net.ipv4.tcp_congestion_control = bbr
net.core.netdev_max_backlog = 5000
net.ipv4.tcp_max_syn_backlog = 4096
net.ipv4.tcp_tw_reuse = 1
net.ipv4.ip_local_port_range = 1024 65535
```

#### 11.1.2 네트워크 인터페이스 최적화

```bash
# NIC 큐 설정
ethtool -L eth0 combined 8

# 인터럽트 분산
echo 2 > /proc/irq/24/smp_affinity
echo 4 > /proc/irq/25/smp_affinity
echo 8 > /proc/irq/26/smp_affinity
```

### 11.2 시스템 최적화

#### 11.2.1 커널 매개변수 튜닝

```bash
# /etc/security/limits.conf
* soft nofile 65536
* hard nofile 65536
* soft nproc 32768
* hard nproc 32768

# Huge Pages 설정
echo 2048 > /sys/kernel/mm/hugepages/hugepages-2048kB/nr_hugepages

# I/O 스케줄러 최적화
echo mq-deadline > /sys/block/sda/queue/scheduler
```

## 12. 인프라 자동화

### 12.1 Terraform 인프라 코드

#### 12.1.1 메인 구성

```hcl
# main.tf
provider "vsphere" {
  user           = var.vsphere_user
  password       = var.vsphere_password
  vsphere_server = var.vsphere_server
}

# 가상머신 템플릿
resource "vsphere_virtual_machine" "mail_servers" {
  count            = 3
  name             = "mail-server-${count.index + 1}"
  resource_pool_id = data.vsphere_resource_pool.pool.id
  datastore_id     = data.vsphere_datastore.datastore.id

  num_cpus = 8
  memory   = 16384
  guest_id = data.vsphere_virtual_machine.template.guest_id

  network_interface {
    network_id = data.vsphere_network.network.id
  }

  disk {
    label = "disk0"
    size  = 100
  }

  clone {
    template_uuid = data.vsphere_virtual_machine.template.id

    customize {
      linux_options {
        host_name = "mail-server-${count.index + 1}"
        domain    = "company.com"
      }

      network_interface {
        ipv4_address = "10.0.3.${count.index + 20}"
        ipv4_netmask = 24
      }

      ipv4_gateway = "10.0.3.1"
      dns_server_list = ["8.8.8.8", "8.8.4.4"]
    }
  }
}
```

### 12.2 Ansible 구성 관리

#### 12.2.1 Playbook 구조

```yaml
# site.yml
---
- hosts: mail_servers
  become: yes
  roles:
    - common
    - postfix
    - dovecot
    - monitoring

- hosts: web_servers
  become: yes
  roles:
    - common
    - nginx
    - ssl_certificates
    - monitoring

- hosts: db_servers
  become: yes
  roles:
    - common
    - postgresql
    - patroni
    - monitoring
```

#### 12.2.2 역할 예시 (Postfix)

```yaml
# roles/postfix/tasks/main.yml
---
- name: Install Postfix
  package:
    name: postfix
    state: present

- name: Configure Postfix
  template:
    src: main.cf.j2
    dest: /etc/postfix/main.cf
    backup: yes
  notify: restart postfix

- name: Start and enable Postfix
  service:
    name: postfix
    state: started
    enabled: yes
```

---

**작성일**: 2025년 8월 14일  
**작성자**: 인프라팀  
**버전**: 1.0  
**검토**: 시스템 운영팀 승인
