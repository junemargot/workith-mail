# 배포 및 운영 가이드

## 개요

본 문서는 기업용 메일 시스템의 배포 아키텍처와 운영 가이드라인을 제시합니다. 10,000명 규모의 사용자를 안정적으로 서비스하기 위한 배포 전략, CI/CD 파이프라인, 인프라 구성, 모니터링, 백업 및 재해 복구 절차를 포괄적으로 다룹니다.

## 1. 배포 아키텍처

### 1.1 환경별 아키텍처 설계

#### 3-Tier 아키텍처

```
[Internet]
    ↓
[Load Balancer (L4/L7)]
    ↓
[Web/Application Tier]
    ↓
[Database Tier]
```

#### 환경별 구성

```
Production Environment (운영)
├── Load Balancer: 2대 (Active-Standby)
├── Web/App Servers: 4대 (Auto Scaling 지원)
├── Database: Master-Slave (1:2) + Read Replica (2대)
├── Cache: Redis Cluster (3 Master, 3 Slave)
└── Storage: ECM 연동 + Local NAS

Staging Environment (스테이징)
├── Load Balancer: 1대
├── Web/App Servers: 2대
├── Database: Master-Slave (1:1)
├── Cache: Redis Single Instance
└── Storage: ECM 스테이징 연동

Development Environment (개발)
├── Web/App Server: 1대
├── Database: Single Instance
├── Cache: Redis Single Instance
└── Storage: 로컬 파일 시스템
```

### 1.2 컨테이너화 전략

#### Docker 기반 컨테이너 구성

```dockerfile
# Multi-stage Dockerfile
FROM gradle:7.6-jdk17 AS builder

WORKDIR /app
COPY . .
RUN ./gradlew clean build -x test

FROM openjdk:17-jre-slim AS runtime

# 운영 최적화
RUN apt-get update && apt-get install -y \
    curl \
    dumb-init \
    && rm -rf /var/lib/apt/lists/*

# 애플리케이션 사용자 생성
RUN groupadd -r mailapp && useradd -r -g mailapp mailapp

WORKDIR /app

# JAR 파일 복사
COPY --from=builder /app/build/libs/workith-mail-*.jar app.jar

# JVM 튜닝 옵션
ENV JAVA_OPTS="-server -Xms2g -Xmx4g -XX:+UseG1GC -XX:MaxGCPauseMillis=200 \
               -XX:+UseStringDeduplication -XX:+OptimizeStringConcat \
               -Djava.security.egd=file:/dev/./urandom"

# 헬스체크
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
    CMD curl -f http://localhost:8080/actuator/health || exit 1

# 사용자 권한 설정
RUN chown -R mailapp:mailapp /app
USER mailapp

EXPOSE 8080

ENTRYPOINT ["dumb-init", "--"]
CMD ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
```

#### Kubernetes 배포 매니페스트

```yaml
# k8s/deployment.yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: workith-mail
  namespace: mail-system
  labels:
    app: workith-mail
    version: v1.0.0
spec:
  replicas: 4
  strategy:
    type: RollingUpdate
    rollingUpdate:
      maxSurge: 1
      maxUnavailable: 1
  selector:
    matchLabels:
      app: workith-mail
  template:
    metadata:
      labels:
        app: workith-mail
        version: v1.0.0
    spec:
      serviceAccountName: workith-mail-sa
      securityContext:
        runAsNonRoot: true
        runAsUser: 1000
        fsGroup: 1000
      containers:
        - name: workith-mail
          image: workith/mail:v1.0.0
          ports:
            - containerPort: 8080
              name: http
            - containerPort: 9090
              name: metrics
          env:
            - name: SPRING_PROFILES_ACTIVE
              value: "production"
            - name: DATABASE_URL
              valueFrom:
                secretKeyRef:
                  name: db-credentials
                  key: url
            - name: REDIS_URL
              valueFrom:
                configMapKeyRef:
                  name: redis-config
                  key: url
          resources:
            requests:
              memory: "2Gi"
              cpu: "1000m"
            limits:
              memory: "4Gi"
              cpu: "2000m"
          livenessProbe:
            httpGet:
              path: /actuator/health/liveness
              port: 8080
            initialDelaySeconds: 60
            periodSeconds: 30
            timeoutSeconds: 10
          readinessProbe:
            httpGet:
              path: /actuator/health/readiness
              port: 8080
            initialDelaySeconds: 30
            periodSeconds: 10
            timeoutSeconds: 5
          volumeMounts:
            - name: config-volume
              mountPath: /app/config
            - name: logs-volume
              mountPath: /app/logs
      volumes:
        - name: config-volume
          configMap:
            name: mail-config
        - name: logs-volume
          persistentVolumeClaim:
            claimName: mail-logs-pvc

---
apiVersion: v1
kind: Service
metadata:
  name: workith-mail-service
  namespace: mail-system
spec:
  selector:
    app: workith-mail
  ports:
    - name: http
      port: 80
      targetPort: 8080
    - name: metrics
      port: 9090
      targetPort: 9090
  type: ClusterIP

---
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: workith-mail-ingress
  namespace: mail-system
  annotations:
    nginx.ingress.kubernetes.io/ssl-redirect: "true"
    nginx.ingress.kubernetes.io/force-ssl-redirect: "true"
    cert-manager.io/cluster-issuer: "letsencrypt-prod"
spec:
  ingressClassName: nginx
  tls:
    - hosts:
        - mail.company.com
      secretName: mail-tls-secret
  rules:
    - host: mail.company.com
      http:
        paths:
          - path: /
            pathType: Prefix
            backend:
              service:
                name: workith-mail-service
                port:
                  number: 80
```

## 2. CI/CD 파이프라인 구성

### 2.1 GitOps 기반 CD 전략

#### Pipeline 아키텍처

```
[Developer Push] → [GitHub] → [GitHub Actions] → [Build & Test]
                                    ↓
[Security Scan] → [Docker Build] → [Registry Push] → [ArgoCD]
                                                          ↓
[Kubernetes Cluster] ← [Config Repository] ← [GitOps Update]
```

#### GitHub Actions 워크플로우

```yaml
# .github/workflows/ci-cd.yml
name: CI/CD Pipeline

on:
  push:
    branches: [main, develop]
  pull_request:
    branches: [main]

env:
  REGISTRY: ghcr.io
  IMAGE_NAME: workith/mail
  JAVA_VERSION: "17"

jobs:
  test:
    runs-on: ubuntu-latest
    services:
      postgres:
        image: postgres:14
        env:
          POSTGRES_PASSWORD: test
        options: --health-cmd pg_isready --health-interval 10s --health-timeout 5s --health-retries 5
      redis:
        image: redis:7
        options: --health-cmd "redis-cli ping" --health-interval 10s --health-timeout 5s --health-retries 5

    steps:
      - name: Checkout code
        uses: actions/checkout@v4

      - name: Set up JDK
        uses: actions/setup-java@v3
        with:
          java-version: ${{ env.JAVA_VERSION }}
          distribution: "temurin"

      - name: Cache Gradle dependencies
        uses: actions/cache@v3
        with:
          path: |
            ~/.gradle/caches
            ~/.gradle/wrapper
          key: ${{ runner.os }}-gradle-${{ hashFiles('**/*.gradle*') }}

      - name: Run tests
        run: ./gradlew test integrationTest jacocoTestReport

      - name: Publish test results
        uses: EnricoMi/publish-unit-test-result-action@v2
        if: always()
        with:
          files: build/test-results/**/*.xml

      - name: Upload coverage reports
        uses: codecov/codecov-action@v3
        with:
          file: build/reports/jacoco/test/jacocoTestReport.xml

  security-scan:
    runs-on: ubuntu-latest
    needs: test
    steps:
      - name: Checkout code
        uses: actions/checkout@v4

      - name: Run Trivy vulnerability scanner
        uses: aquasecurity/trivy-action@master
        with:
          scan-type: "fs"
          scan-ref: "."
          format: "sarif"
          output: "trivy-results.sarif"

      - name: Upload Trivy scan results
        uses: github/codeql-action/upload-sarif@v2
        with:
          sarif_file: "trivy-results.sarif"

      - name: OWASP Dependency Check
        uses: dependency-check/Dependency-Check_Action@main
        with:
          project: "workith-mail"
          path: "."
          format: "ALL"

  build-and-push:
    runs-on: ubuntu-latest
    needs: [test, security-scan]
    if: github.ref == 'refs/heads/main'
    permissions:
      contents: read
      packages: write

    steps:
      - name: Checkout code
        uses: actions/checkout@v4

      - name: Set up Docker Buildx
        uses: docker/setup-buildx-action@v2

      - name: Log in to Container Registry
        uses: docker/login-action@v2
        with:
          registry: ${{ env.REGISTRY }}
          username: ${{ github.actor }}
          password: ${{ secrets.GITHUB_TOKEN }}

      - name: Extract metadata
        id: meta
        uses: docker/metadata-action@v4
        with:
          images: ${{ env.REGISTRY }}/${{ env.IMAGE_NAME }}
          tags: |
            type=ref,event=branch
            type=ref,event=pr
            type=sha,prefix={{branch}}-
            type=raw,value=latest,enable={{is_default_branch}}

      - name: Build and push Docker image
        uses: docker/build-push-action@v4
        with:
          context: .
          platforms: linux/amd64,linux/arm64
          push: true
          tags: ${{ steps.meta.outputs.tags }}
          labels: ${{ steps.meta.outputs.labels }}
          cache-from: type=gha
          cache-to: type=gha,mode=max

  deploy:
    runs-on: ubuntu-latest
    needs: build-and-push
    if: github.ref == 'refs/heads/main'
    environment:
      name: production
      url: https://mail.company.com

    steps:
      - name: Checkout GitOps repository
        uses: actions/checkout@v4
        with:
          repository: company/gitops-configs
          token: ${{ secrets.GITOPS_TOKEN }}
          path: gitops

      - name: Update deployment manifest
        run: |
          cd gitops/apps/mail-system
          sed -i 's|image: .*|image: ${{ env.REGISTRY }}/${{ env.IMAGE_NAME }}:main-${{ github.sha }}|' deployment.yaml

      - name: Commit and push changes
        run: |
          cd gitops
          git config user.name "GitHub Actions"
          git config user.email "actions@github.com"
          git add .
          git commit -m "Update mail system image to main-${{ github.sha }}"
          git push
```

### 2.2 배포 전략

#### Blue-Green 배포

```yaml
# blue-green-deployment.yaml
apiVersion: argoproj.io/v1alpha1
kind: Rollout
metadata:
  name: workith-mail-rollout
  namespace: mail-system
spec:
  replicas: 4
  strategy:
    blueGreen:
      activeService: workith-mail-active
      previewService: workith-mail-preview
      autoPromotionEnabled: false
      scaleDownDelaySeconds: 30
      prePromotionAnalysis:
        templates:
          - templateName: success-rate
        args:
          - name: service-name
            value: workith-mail-preview.mail-system.svc.cluster.local
      postPromotionAnalysis:
        templates:
          - templateName: success-rate
        args:
          - name: service-name
            value: workith-mail-active.mail-system.svc.cluster.local
  selector:
    matchLabels:
      app: workith-mail
  template:
    metadata:
      labels:
        app: workith-mail
    spec:
      containers:
        - name: workith-mail
          image: workith/mail:latest
          ports:
            - containerPort: 8080

---
apiVersion: argoproj.io/v1alpha1
kind: AnalysisTemplate
metadata:
  name: success-rate
  namespace: mail-system
spec:
  args:
    - name: service-name
  metrics:
    - name: success-rate
      initialDelay: 60s
      interval: 20s
      count: 5
      successCondition: result[0] >= 0.95
      provider:
        prometheus:
          address: http://prometheus.monitoring.svc.cluster.local:9090
          query: |
            sum(rate(http_requests_total{service="{{args.service-name}}",status!~"5.."}[2m])) /
            sum(rate(http_requests_total{service="{{args.service-name}}"}[2m]))
```

#### Canary 배포

```yaml
# canary-deployment.yaml
apiVersion: argoproj.io/v1alpha1
kind: Rollout
metadata:
  name: workith-mail-canary
  namespace: mail-system
spec:
  replicas: 4
  strategy:
    canary:
      maxSurge: "25%"
      maxUnavailable: 0
      steps:
        - setWeight: 10
        - pause:
            duration: 2m
        - analysis:
            templates:
              - templateName: canary-analysis
            args:
              - name: canary-hash
                valueFrom:
                  podTemplateHashValue: Latest
        - setWeight: 25
        - pause:
            duration: 5m
        - setWeight: 50
        - pause:
            duration: 10m
        - setWeight: 75
        - pause:
            duration: 10m
      trafficRouting:
        nginx:
          stableIngress: workith-mail-ingress
          annotationPrefix: nginx.ingress.kubernetes.io
          additionalIngressAnnotations:
            canary-by-header: X-Canary
            canary-by-header-value: "true"
```

## 3. 인프라 요구사항 및 확장성

### 3.1 서버 사양 및 구성

#### 운영 환경 서버 스펙

```yaml
Production Infrastructure Specification:

Load Balancer:
  - Type: NGINX Plus / F5 BIG-IP
  - Instances: 2 (Active-Standby)
  - Specs: 8vCPU, 16GB RAM, 100GB SSD
  - Network: 10Gbps
  - SSL Termination: Supported

Application Servers:
  - Type: Container (Kubernetes)
  - Instances: 4 (Auto-scaling 2-8)
  - Specs: 4vCPU, 8GB RAM, 50GB SSD per pod
  - JVM Memory: -Xms2g -Xmx6g
  - Resource Limits: CPU 2000m, Memory 8Gi

Database Servers:
  - Primary Database:
      - Type: PostgreSQL 14
      - Specs: 16vCPU, 64GB RAM, 2TB SSD (NVMe)
      - Connection Pool: 200 connections
      - Backup: PITR enabled

  - Read Replicas (2 instances):
      - Specs: 8vCPU, 32GB RAM, 1TB SSD
      - Replication: Streaming replication
      - Purpose: Read queries, Reporting

Cache Servers:
  - Type: Redis Cluster
  - Instances: 6 (3 Master, 3 Slave)
  - Specs: 4vCPU, 16GB RAM, 100GB SSD per instance
  - Memory Allocation: 12GB per instance
  - Persistence: AOF + RDB

File Storage:
  - Type: NFS/Ceph Cluster
  - Capacity: 50TB (with ECM integration)
  - Replication: 3-way replication
  - Backup: Daily incremental, Weekly full

Monitoring Stack:
  - Prometheus: 8vCPU, 32GB RAM, 1TB SSD
  - Grafana: 4vCPU, 8GB RAM, 100GB SSD
  - ELK Stack: 16vCPU, 64GB RAM, 2TB SSD
```

### 3.2 자동 확장 정책

#### Horizontal Pod Autoscaler (HPA)

```yaml
# hpa.yaml
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: workith-mail-hpa
  namespace: mail-system
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: workith-mail
  minReplicas: 2
  maxReplicas: 8
  metrics:
    - type: Resource
      resource:
        name: cpu
        target:
          type: Utilization
          averageUtilization: 70
    - type: Resource
      resource:
        name: memory
        target:
          type: Utilization
          averageUtilization: 80
    - type: Pods
      pods:
        metric:
          name: mail_queue_length
        target:
          type: AverageValue
          averageValue: "100"
  behavior:
    scaleDown:
      stabilizationWindowSeconds: 300
      policies:
        - type: Percent
          value: 10
          periodSeconds: 60
    scaleUp:
      stabilizationWindowSeconds: 0
      policies:
        - type: Percent
          value: 100
          periodSeconds: 15
        - type: Pods
          value: 2
          periodSeconds: 60
```

#### Vertical Pod Autoscaler (VPA)

```yaml
# vpa.yaml
apiVersion: autoscaling.k8s.io/v1
kind: VerticalPodAutoscaler
metadata:
  name: workith-mail-vpa
  namespace: mail-system
spec:
  targetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: workith-mail
  updatePolicy:
    updateMode: "Auto"
  resourcePolicy:
    containerPolicies:
      - containerName: workith-mail
        maxAllowed:
          cpu: 4
          memory: 8Gi
        minAllowed:
          cpu: 500m
          memory: 1Gi
        controlledResources: ["cpu", "memory"]
```

### 3.3 네트워크 및 보안 구성

#### Network Policy

```yaml
# network-policy.yaml
apiVersion: networking.k8s.io/v1
kind: NetworkPolicy
metadata:
  name: workith-mail-network-policy
  namespace: mail-system
spec:
  podSelector:
    matchLabels:
      app: workith-mail
  policyTypes:
    - Ingress
    - Egress
  ingress:
    - from:
        - namespaceSelector:
            matchLabels:
              name: ingress-nginx
        - namespaceSelector:
            matchLabels:
              name: monitoring
      ports:
        - protocol: TCP
          port: 8080
        - protocol: TCP
          port: 9090
  egress:
    - to:
        - namespaceSelector:
            matchLabels:
              name: database
      ports:
        - protocol: TCP
          port: 5432
    - to:
        - namespaceSelector:
            matchLabels:
              name: cache
      ports:
        - protocol: TCP
          port: 6379
    - to: [] # Allow external API calls
      ports:
        - protocol: TCP
          port: 443
        - protocol: TCP
          port: 80
```

## 4. 모니터링 및 알림 설정

### 4.1 모니터링 스택 구성

#### Prometheus 설정

```yaml
# prometheus-config.yaml
global:
  scrape_interval: 15s
  evaluation_interval: 15s

rule_files:
  - "mail_system_rules.yml"

scrape_configs:
  - job_name: "workith-mail"
    kubernetes_sd_configs:
      - role: pod
        namespaces:
          names:
            - mail-system
    relabel_configs:
      - source_labels: [__meta_kubernetes_pod_annotation_prometheus_io_scrape]
        action: keep
        regex: true
      - source_labels: [__meta_kubernetes_pod_annotation_prometheus_io_path]
        action: replace
        target_label: __metrics_path__
        regex: (.+)
      - source_labels:
          [__address__, __meta_kubernetes_pod_annotation_prometheus_io_port]
        action: replace
        regex: ([^:]+)(?::\d+)?;(\d+)
        replacement: $1:$2
        target_label: __address__

  - job_name: "postgres-exporter"
    static_configs:
      - targets: ["postgres-exporter:9187"]

  - job_name: "redis-exporter"
    static_configs:
      - targets: ["redis-exporter:9121"]

alerting:
  alertmanagers:
    - static_configs:
        - targets:
            - alertmanager:9093
```

#### 메일 시스템 특화 메트릭

```java
@Component
public class MailSystemMetrics {

    private final Counter mailsSentCounter;
    private final Counter mailsReceivedCounter;
    private final Histogram mailProcessingTime;
    private final Gauge activeUsersGauge;
    private final Counter attachmentUploadCounter;

    public MailSystemMetrics(MeterRegistry meterRegistry) {
        this.mailsSentCounter = Counter.builder("mail.sent.total")
            .description("Total number of sent mails")
            .tag("type", "sent")
            .register(meterRegistry);

        this.mailsReceivedCounter = Counter.builder("mail.received.total")
            .description("Total number of received mails")
            .register(meterRegistry);

        this.mailProcessingTime = Timer.builder("mail.processing.seconds")
            .description("Mail processing time")
            .register(meterRegistry);

        this.activeUsersGauge = Gauge.builder("mail.active.users")
            .description("Number of active users")
            .register(meterRegistry, this, MailSystemMetrics::getActiveUserCount);

        this.attachmentUploadCounter = Counter.builder("mail.attachment.upload.total")
            .description("Total number of attachment uploads")
            .register(meterRegistry);
    }

    public void incrementMailsSent(String priority) {
        mailsSentCounter.increment(Tags.of("priority", priority));
    }

    public void recordMailProcessingTime(Duration duration) {
        mailProcessingTime.record(duration);
    }

    private double getActiveUserCount() {
        // 활성 사용자 수 계산 로직
        return activeSessionService.getActiveUserCount();
    }
}
```

### 4.2 Grafana 대시보드

#### 메일 시스템 대시보드

```json
{
  "dashboard": {
    "title": "Mail System Monitoring",
    "panels": [
      {
        "title": "Mail Processing Rate",
        "type": "graph",
        "targets": [
          {
            "expr": "rate(mail_sent_total[5m])",
            "legendFormat": "Mails Sent/sec"
          },
          {
            "expr": "rate(mail_received_total[5m])",
            "legendFormat": "Mails Received/sec"
          }
        ]
      },
      {
        "title": "Response Time",
        "type": "graph",
        "targets": [
          {
            "expr": "histogram_quantile(0.95, rate(http_request_duration_seconds_bucket[5m]))",
            "legendFormat": "95th percentile"
          },
          {
            "expr": "histogram_quantile(0.50, rate(http_request_duration_seconds_bucket[5m]))",
            "legendFormat": "50th percentile"
          }
        ]
      },
      {
        "title": "Error Rate",
        "type": "graph",
        "targets": [
          {
            "expr": "rate(http_requests_total{status=~\"5..\"}[5m]) / rate(http_requests_total[5m]) * 100",
            "legendFormat": "5xx Error Rate %"
          }
        ]
      },
      {
        "title": "Database Connections",
        "type": "graph",
        "targets": [
          {
            "expr": "postgres_stat_database_numbackends",
            "legendFormat": "Active Connections"
          }
        ]
      },
      {
        "title": "JVM Memory Usage",
        "type": "graph",
        "targets": [
          {
            "expr": "jvm_memory_used_bytes{area=\"heap\"} / jvm_memory_max_bytes{area=\"heap\"} * 100",
            "legendFormat": "Heap Usage %"
          }
        ]
      }
    ]
  }
}
```

### 4.3 알림 규칙 설정

#### Prometheus Alert Rules

```yaml
# mail_system_rules.yml
groups:
  - name: mail_system_alerts
    rules:
      - alert: HighErrorRate
        expr: rate(http_requests_total{status=~"5.."}[5m]) / rate(http_requests_total[5m]) > 0.05
        for: 5m
        labels:
          severity: critical
          service: mail-system
        annotations:
          summary: "High error rate detected"
          description: "Error rate is {{ $value }}% for the last 5 minutes"

      - alert: HighResponseTime
        expr: histogram_quantile(0.95, rate(http_request_duration_seconds_bucket[5m])) > 5
        for: 2m
        labels:
          severity: warning
          service: mail-system
        annotations:
          summary: "High response time detected"
          description: "95th percentile response time is {{ $value }} seconds"

      - alert: DatabaseConnectionsHigh
        expr: postgres_stat_database_numbackends / postgres_settings_max_connections > 0.8
        for: 5m
        labels:
          severity: warning
          service: database
        annotations:
          summary: "Database connection pool nearly exhausted"
          description: "Connection usage is {{ $value }}% of maximum"

      - alert: MemoryUsageHigh
        expr: jvm_memory_used_bytes{area="heap"} / jvm_memory_max_bytes{area="heap"} > 0.9
        for: 5m
        labels:
          severity: warning
          service: mail-system
        annotations:
          summary: "JVM heap memory usage is high"
          description: "Heap memory usage is {{ $value }}%"

      - alert: MailQueueBacklog
        expr: mail_queue_length > 1000
        for: 10m
        labels:
          severity: critical
          service: mail-system
        annotations:
          summary: "Mail processing queue has large backlog"
          description: "{{ $value }} mails are queued for processing"

      - alert: ServiceDown
        expr: up{job="workith-mail"} == 0
        for: 1m
        labels:
          severity: critical
          service: mail-system
        annotations:
          summary: "Mail service is down"
          description: "Mail system service has been down for more than 1 minute"
```

#### AlertManager 설정

```yaml
# alertmanager.yml
global:
  smtp_smarthost: "smtp.company.com:587"
  smtp_from: "alerts@company.com"
  smtp_auth_username: "alerts@company.com"
  smtp_auth_password: "password"

route:
  group_by: ["alertname", "cluster", "service"]
  group_wait: 10s
  group_interval: 10s
  repeat_interval: 1h
  receiver: "default-receiver"
  routes:
    - match:
        severity: critical
      receiver: "critical-alerts"
      group_wait: 10s
      repeat_interval: 5m
    - match:
        severity: warning
      receiver: "warning-alerts"
      group_wait: 30s
      repeat_interval: 30m

receivers:
  - name: "default-receiver"
    email_configs:
      - to: "ops-team@company.com"
        subject: "[Alert] {{ .GroupLabels.alertname }}"
        body: |
          {{ range .Alerts }}
          Alert: {{ .Annotations.summary }}
          Description: {{ .Annotations.description }}
          {{ end }}

  - name: "critical-alerts"
    email_configs:
      - to: "ops-team@company.com,management@company.com"
        subject: "[CRITICAL] {{ .GroupLabels.alertname }}"
    slack_configs:
      - api_url: "https://hooks.slack.com/services/..."
        channel: "#critical-alerts"
        title: "Critical Alert - Mail System"

  - name: "warning-alerts"
    email_configs:
      - to: "ops-team@company.com"
        subject: "[WARNING] {{ .GroupLabels.alertname }}"
    slack_configs:
      - api_url: "https://hooks.slack.com/services/..."
        channel: "#alerts"
        title: "Warning - Mail System"
```

## 5. 백업 및 재해 복구 절차

### 5.1 백업 전략

#### 계층별 백업 정책

```yaml
Backup Strategy:

Database Backup:
  - Full Backup: Daily at 02:00 AM
  - Incremental Backup: Every 4 hours
  - Transaction Log Backup: Every 15 minutes
  - Retention: 30 days (daily), 12 months (weekly), 7 years (monthly)
  - Storage: Primary site + remote site replication

Application Configuration:
  - GitOps repository backup: Real-time
  - Kubernetes manifests: Version controlled
  - Secrets and ConfigMaps: Encrypted backup daily

File Storage:
  - ECM system integration: Handled by ECM system
  - Local attachments: Daily incremental backup
  - Logs: 90 days retention, compressed after 7 days

System State:
  - VM snapshots: Weekly
  - Container registry: Multi-region replication
  - Infrastructure as Code: Git version control
```

#### PostgreSQL 백업 스크립트

```bash
#!/bin/bash
# backup-database.sh

set -euo pipefail

# Configuration
DB_HOST="${DB_HOST:-localhost}"
DB_PORT="${DB_PORT:-5432}"
DB_NAME="${DB_NAME:-workith_mail}"
DB_USER="${DB_USER:-postgres}"
BACKUP_DIR="${BACKUP_DIR:-/backup/postgres}"
RETENTION_DAYS="${RETENTION_DAYS:-30}"

# Create backup directory
mkdir -p "$BACKUP_DIR"

# Generate backup filename
TIMESTAMP=$(date +%Y%m%d_%H%M%S)
BACKUP_FILE="$BACKUP_DIR/workith_mail_$TIMESTAMP.sql"

# Perform backup
echo "Starting database backup..."
pg_dump -h "$DB_HOST" -p "$DB_PORT" -U "$DB_USER" -d "$DB_NAME" \
    --verbose --clean --no-owner --no-privileges \
    --format=custom > "$BACKUP_FILE"

# Compress backup
gzip "$BACKUP_FILE"
BACKUP_FILE="${BACKUP_FILE}.gz"

echo "Backup completed: $BACKUP_FILE"

# Verify backup integrity
echo "Verifying backup integrity..."
gunzip -t "$BACKUP_FILE"

# Upload to remote storage
echo "Uploading to remote storage..."
aws s3 cp "$BACKUP_FILE" "s3://company-backups/mail-system/database/"

# Clean up old backups
echo "Cleaning up old backups..."
find "$BACKUP_DIR" -name "workith_mail_*.sql.gz" -mtime +$RETENTION_DAYS -delete

# Log backup completion
echo "Database backup completed successfully at $(date)"
logger "workith-mail: Database backup completed successfully"
```

#### Kubernetes 백업 (Velero)

```yaml
# velero-backup.yaml
apiVersion: velero.io/v1
kind: Schedule
metadata:
  name: mail-system-backup
  namespace: velero
spec:
  schedule: "0 2 * * *" # Daily at 2 AM
  template:
    includedNamespaces:
      - mail-system
      - mail-config
    storageLocation: aws-backup
    volumeSnapshotLocations:
      - aws-snapshot
    ttl: 720h # 30 days
    hooks:
      resources:
        - name: postgres-backup-hook
          includedNamespaces:
            - database
          excludedNamespaces: []
          includedResources: []
          excludedResources: []
          labelSelector:
            matchLabels:
              app: postgres
          pre:
            - exec:
                container: postgres
                command:
                  - /bin/bash
                  - -c
                  - "pg_dump workith_mail > /tmp/backup.sql"
                onError: Fail
                timeout: 10m
          post:
            - exec:
                container: postgres
                command:
                  - /bin/bash
                  - -c
                  - "rm -f /tmp/backup.sql"
```

### 5.2 재해 복구 계획

#### 복구 시나리오별 RTO/RPO

```
Disaster Recovery Objectives:

Scenario 1: Application Server Failure
- Detection Time: < 1 minute (health check)
- Recovery Time Objective (RTO): < 5 minutes
- Recovery Point Objective (RPO): 0 (no data loss)
- Method: Auto-scaling, Load balancer failover

Scenario 2: Database Primary Failure
- Detection Time: < 2 minutes
- RTO: < 10 minutes (automatic failover)
- RPO: < 1 minute (streaming replication)
- Method: Automatic failover to read replica

Scenario 3: Complete Data Center Failure
- Detection Time: < 5 minutes
- RTO: < 4 hours
- RPO: < 15 minutes (last backup)
- Method: Failover to secondary site

Scenario 4: Data Corruption
- Detection Time: Variable (depends on detection)
- RTO: < 2 hours
- RPO: Last known good backup
- Method: Point-in-time recovery
```

#### 재해 복구 스크립트

```bash
#!/bin/bash
# disaster-recovery.sh

set -euo pipefail

RECOVERY_TYPE=${1:-""}
RECOVERY_POINT=${2:-"latest"}

function log() {
    echo "[$(date '+%Y-%m-%d %H:%M:%S')] $1" | tee -a /var/log/disaster-recovery.log
}

function database_recovery() {
    log "Starting database recovery..."

    # Stop current database
    kubectl scale deployment postgres --replicas=0 -n database

    # Restore from backup
    BACKUP_FILE=$(aws s3 ls s3://company-backups/mail-system/database/ | grep "$RECOVERY_POINT" | tail -1 | awk '{print $4}')

    if [[ -z "$BACKUP_FILE" ]]; then
        log "ERROR: No backup file found for recovery point: $RECOVERY_POINT"
        exit 1
    fi

    log "Restoring from backup: $BACKUP_FILE"

    # Download backup
    aws s3 cp "s3://company-backups/mail-system/database/$BACKUP_FILE" /tmp/

    # Create new database instance
    kubectl apply -f k8s/postgres-recovery.yaml -n database

    # Wait for database to be ready
    kubectl wait --for=condition=Ready pod -l app=postgres-recovery -n database --timeout=300s

    # Restore database
    gunzip -c "/tmp/$BACKUP_FILE" | kubectl exec -i postgres-recovery-0 -n database -- psql -U postgres -d workith_mail

    # Switch traffic to recovered database
    kubectl patch service postgres -p '{"spec":{"selector":{"app":"postgres-recovery"}}}' -n database

    log "Database recovery completed"
}

function application_recovery() {
    log "Starting application recovery..."

    # Scale up application
    kubectl scale deployment workith-mail --replicas=4 -n mail-system

    # Wait for pods to be ready
    kubectl rollout status deployment/workith-mail -n mail-system --timeout=600s

    # Verify health
    kubectl get pods -l app=workith-mail -n mail-system

    log "Application recovery completed"
}

function full_site_recovery() {
    log "Starting full site recovery..."

    # Restore from Velero backup
    BACKUP_NAME=$(velero backup get | grep mail-system | grep Completed | tail -1 | awk '{print $1}')

    if [[ -z "$BACKUP_NAME" ]]; then
        log "ERROR: No completed backup found"
        exit 1
    fi

    log "Restoring from Velero backup: $BACKUP_NAME"

    # Create restore
    velero restore create mail-system-restore-$(date +%s) --from-backup "$BACKUP_NAME"

    # Wait for restore to complete
    while [[ $(velero restore get mail-system-restore-* | grep InProgress | wc -l) -gt 0 ]]; do
        log "Waiting for restore to complete..."
        sleep 30
    done

    log "Full site recovery completed"
}

case "$RECOVERY_TYPE" in
    "database")
        database_recovery
        ;;
    "application")
        application_recovery
        ;;
    "full")
        full_site_recovery
        ;;
    *)
        echo "Usage: $0 {database|application|full} [recovery_point]"
        exit 1
        ;;
esac

log "Disaster recovery completed successfully"
```

## 6. 성능 튜닝 가이드라인

### 6.1 JVM 튜닝

#### 운영 환경 JVM 설정

```bash
# JVM 튜닝 옵션
JAVA_OPTS="
-server
-Xms4g
-Xmx6g
-XX:NewRatio=3
-XX:SurvivorRatio=8
-XX:MetaspaceSize=512m
-XX:MaxMetaspaceSize=1g
-XX:+UseG1GC
-XX:G1HeapRegionSize=16m
-XX:G1ReservePercent=25
-XX:InitiatingHeapOccupancyPercent=30
-XX:MaxGCPauseMillis=200
-XX:+UseG1MixedGCLiveThresholdPercent=85
-XX:+UseStringDeduplication
-XX:+OptimizeStringConcat
-XX:+UseCompressedOops
-XX:+UseCompressedClassPointers
-XX:+UnlockExperimentalVMOptions
-XX:+UseCGroupMemoryLimitForHeap
-Djava.security.egd=file:/dev/./urandom
-Djava.awt.headless=true
-Dfile.encoding=UTF-8
-Duser.timezone=Asia/Seoul

# GC 로깅 (Java 17)
-Xlog:gc*:gc.log:time,tags
-Xlog:gc+heap=info:gc-heap.log:time,tags

# JIT 컴파일러 최적화
-XX:+TieredCompilation
-XX:TieredStopAtLevel=4
-XX:ReservedCodeCacheSize=256m
-XX:InitialCodeCacheSize=64m

# 메모리 누수 디버깅 (개발/테스트 환경)
-XX:+HeapDumpOnOutOfMemoryError
-XX:HeapDumpPath=/app/logs/
-XX:+PrintGCDetails
-XX:+PrintGCTimeStamps
"
```

### 6.2 데이터베이스 튜닝

#### PostgreSQL 성능 최적화

```sql
-- postgresql.conf 주요 설정
-- 메모리 설정
shared_buffers = 16GB                    -- 총 메모리의 25%
effective_cache_size = 48GB              -- 총 메모리의 75%
work_mem = 256MB                         -- 복잡한 쿼리용
maintenance_work_mem = 2GB               -- VACUUM, CREATE INDEX 등
wal_buffers = 64MB                       -- WAL 버퍼

-- 연결 설정
max_connections = 200                    -- 최대 연결 수
shared_preload_libraries = 'pg_stat_statements,auto_explain'

-- 체크포인트 설정
checkpoint_completion_target = 0.9       -- 체크포인트 완료 목표
wal_checkpoint_timeout = 15min           -- 체크포인트 간격
max_wal_size = 4GB                       -- 최대 WAL 크기

-- 쿼리 성능 설정
random_page_cost = 1.1                   -- SSD 기준
effective_io_concurrency = 200          -- SSD 기준
default_statistics_target = 500         -- 통계 수집 정밀도

-- 로깅 설정
log_statement = 'mod'                    -- 데이터 변경 쿼리 로깅
log_min_duration_statement = 1000       -- 1초 이상 쿼리 로깅
log_slow_queries = on                    -- 느린 쿼리 로깅
auto_explain.log_min_duration = 2000     -- 2초 이상 쿼리 플랜 로깅

-- 인덱스 최적화
CREATE INDEX CONCURRENTLY idx_mail_sender_created ON mail(sender_email, created_at DESC);
CREATE INDEX CONCURRENTLY idx_mail_recipient_status ON mail USING GIN(recipient_emails) WHERE status IN ('SENT', 'DELIVERED');
CREATE INDEX CONCURRENTLY idx_mail_subject_fulltext ON mail USING GIN(to_tsvector('korean', subject));
CREATE INDEX CONCURRENTLY idx_mail_content_fulltext ON mail USING GIN(to_tsvector('korean', content));

-- 파티셔닝 (대용량 테이블)
CREATE TABLE mail_y2024m01 PARTITION OF mail
    FOR VALUES FROM ('2024-01-01') TO ('2024-02-01');

-- 통계 업데이트 자동화
ANALYZE mail;
```

#### 연결 풀 최적화 (HikariCP)

```yaml
# application.yml
spring:
  datasource:
    hikari:
      maximum-pool-size: 50 # CPU 코어 수 * 2-4
      minimum-idle: 10 # 최소 유지 연결
      idle-timeout: 600000 # 10분
      max-lifetime: 1800000 # 30분
      connection-timeout: 30000 # 30초
      validation-timeout: 5000 # 5초
      connection-test-query: "SELECT 1"
      pool-name: "MailSystemCP"

      # 성능 최적화
      auto-commit: false
      read-only: false
      transaction-isolation: TRANSACTION_READ_COMMITTED

      # 연결 속성
      data-source-properties:
        cachePrepStmts: true
        prepStmtCacheSize: 250
        prepStmtCacheSqlLimit: 2048
        useServerPrepStmts: true
        useLocalSessionState: true
        rewriteBatchedStatements: true
        cacheResultSetMetadata: true
        cacheServerConfiguration: true
        elideSetAutoCommits: true
        maintainTimeStats: false
```

### 6.3 캐싱 전략 최적화

#### Redis 성능 튜닝

```conf
# redis.conf
# 메모리 설정
maxmemory 12gb
maxmemory-policy allkeys-lru
maxmemory-samples 10

# 영속성 설정 (성능 우선시)
save ""                                  # RDB 스냅샷 비활성화
appendonly yes                           # AOF 활성화
appendfsync everysec                     # 1초마다 동기화
no-appendfsync-on-rewrite yes           # 리라이트 중 fsync 비활성화
auto-aof-rewrite-percentage 100         # AOF 리라이트 임계값
auto-aof-rewrite-min-size 64mb          # 최소 AOF 크기

# 네트워크 최적화
tcp-keepalive 300                        # TCP keepalive
tcp-backlog 511                          # TCP backlog 큐 크기
timeout 0                                # 클라이언트 타임아웃 비활성화

# 성능 최적화
databases 16                             # 데이터베이스 수
hash-max-ziplist-entries 512            # 해시 최적화
hash-max-ziplist-value 64
list-max-ziplist-size -2
list-compress-depth 0
set-max-intset-entries 512
zset-max-ziplist-entries 128
zset-max-ziplist-value 64
```

#### 애플리케이션 레벨 캐싱

```java
@Configuration
@EnableCaching
public class CacheConfiguration {

    @Bean
    public CacheManager cacheManager(RedisConnectionFactory connectionFactory) {
        RedisCacheManager.Builder builder = RedisCacheManager.RedisCacheManagerBuilder
            .fromConnectionFactory(connectionFactory)
            .cacheDefaults(cacheConfiguration());

        return builder.build();
    }

    private RedisCacheConfiguration cacheConfiguration() {
        return RedisCacheConfiguration.defaultCacheConfig()
            .entryTtl(Duration.ofMinutes(30))
            .serializeKeysWith(RedisSerializationContext.SerializationPair
                .fromSerializer(new StringRedisSerializer()))
            .serializeValuesWith(RedisSerializationContext.SerializationPair
                .fromSerializer(new GenericJackson2JsonRedisSerializer()))
            .disableCachingNullValues();
    }

    @Cacheable(value = "users", key = "#email", unless = "#result == null")
    public User getUserByEmail(String email) {
        return userRepository.findByEmail(email);
    }

    @Cacheable(value = "mailboxes", key = "#userId + ':' + #folderType",
               condition = "#folderType != 'SENT'")
    public List<Mail> getMailsByUserAndFolder(String userId, FolderType folderType) {
        return mailRepository.findByUserIdAndFolder(userId, folderType);
    }

    @CacheEvict(value = "mailboxes", allEntries = true, condition = "#mail.isImportant()")
    public void evictMailCacheAfterSend(Mail mail) {
        // 중요 메일 발송 시 캐시 무효화
    }
}
```

## 7. 운영 런북

### 7.1 일상 운영 절차

#### 운영 체크리스트

```markdown
Daily Operations Checklist

시스템 상태 확인 (매일 09:00):
□ 모든 서비스 헬스체크 상태 확인
□ Grafana 대시보드 메트릭 검토
□ 전날 발생한 알림 및 인시던트 검토
□ 디스크 사용량 및 로그 용량 확인
□ 백업 작업 성공 여부 확인

주간 운영 작업 (매주 화요일):
□ 데이터베이스 통계 업데이트
□ 로그 파일 정리 및 아카이브
□ 보안 패치 검토 및 적용 계획
□ 성능 트렌드 분석
□ 용량 계획 검토

월간 운영 작업 (매월 첫 주):
□ 전체 백업 검증 테스트
□ 재해 복구 절차 검증
□ 보안 취약점 스캔
□ 성능 기준선 업데이트
□ 용량 증설 필요성 검토
```

#### 트러블슈팅 가이드

```bash
#!/bin/bash
# troubleshoot.sh - 메일 시스템 트러블슈팅 도구

function check_system_health() {
    echo "=== System Health Check ==="

    # 서비스 상태 확인
    kubectl get pods -n mail-system
    kubectl get services -n mail-system
    kubectl top nodes
    kubectl top pods -n mail-system

    # 데이터베이스 연결 확인
    kubectl exec -it postgres-0 -n database -- psql -U postgres -c "SELECT version();"

    # Redis 연결 확인
    kubectl exec -it redis-0 -n cache -- redis-cli ping

    echo "Health check completed"
}

function check_application_logs() {
    echo "=== Application Logs Check ==="

    # 최근 에러 로그 확인
    kubectl logs -n mail-system -l app=workith-mail --tail=100 | grep -i error

    # 메일 처리 관련 로그
    kubectl logs -n mail-system -l app=workith-mail --tail=100 | grep -i "mail processing"

    # 데이터베이스 연결 에러
    kubectl logs -n mail-system -l app=workith-mail --tail=100 | grep -i "connection"
}

function analyze_performance() {
    echo "=== Performance Analysis ==="

    # CPU 사용률 확인
    kubectl top pods -n mail-system --sort-by=cpu

    # 메모리 사용률 확인
    kubectl top pods -n mail-system --sort-by=memory

    # 네트워크 연결 상태
    kubectl exec -it workith-mail-0 -n mail-system -- netstat -an | grep ESTABLISHED | wc -l
}

function restart_services() {
    echo "=== Service Restart ==="

    read -p "Are you sure you want to restart services? (y/N): " confirm
    if [[ $confirm == [yY] ]]; then
        kubectl rollout restart deployment/workith-mail -n mail-system
        kubectl rollout status deployment/workith-mail -n mail-system
        echo "Service restarted successfully"
    else
        echo "Service restart cancelled"
    fi
}

case "$1" in
    "health")
        check_system_health
        ;;
    "logs")
        check_application_logs
        ;;
    "performance")
        analyze_performance
        ;;
    "restart")
        restart_services
        ;;
    *)
        echo "Usage: $0 {health|logs|performance|restart}"
        exit 1
        ;;
esac
```

### 7.2 인시던트 대응 절차

#### 장애 대응 매뉴얼

```markdown
Incident Response Procedures

Severity 1 (Critical - 서비스 완전 중단):

1. 즉시 대응팀 호출 (15분 이내)
2. 장애 상황 파악 및 임시 조치
3. 사용자 공지 (30분 이내)
4. 근본 원인 분석 및 해결
5. 서비스 복구 확인
6. 사후 검토 회의 일정

Severity 2 (High - 일부 기능 중단):

1. 대응팀 알림 (30분 이내)
2. 영향 범위 파악
3. 우회 방안 검토
4. 문제 해결 및 복구
5. 사용자 공지 (필요시)

Severity 3 (Medium - 성능 저하):

1. 모니터링 강화
2. 원인 분석
3. 계획된 해결 방안 실행
4. 예방책 수립

Severity 4 (Low - 경미한 문제):

1. 로그 수집 및 분석
2. 다음 정기 점검 시 해결
3. 문서화
```

#### 장애 통신 템플릿

```markdown
장애 공지 템플릿:

=== 서비스 장애 알림 ===
발생 시간: YYYY-MM-DD HH:MM
서비스: 사내 메일 시스템
상태: [조사 중 / 복구 중 / 복구 완료]

== 현상 ==

- 메일 발송/수신 지연 발생
- 웹 메일 접속 불가

== 영향 범위 ==

- 전체 사용자 대상
- 메일 발송/수신 기능

== 대응 상황 ==

- XX:XX - 장애 감지
- XX:XX - 원인 파악 중
- XX:XX - 복구 작업 시작

== 예상 복구 시간 ==

- XX:XX (추정)

추가 업데이트는 30분 간격으로 제공됩니다.
문의: IT헬프데스크 (내선 1234)
```

## 8. 유지보수 절차

### 8.1 정기 유지보수

#### 시스템 업데이트 절차

```bash
#!/bin/bash
# system-maintenance.sh

set -euo pipefail

MAINTENANCE_MODE=${1:-"false"}
UPDATE_TYPE=${2:-"patch"}

function enable_maintenance_mode() {
    echo "Enabling maintenance mode..."

    # 유지보수 페이지 활성화
    kubectl apply -f k8s/maintenance-page.yaml

    # 트래픽 유지보수 페이지로 라우팅
    kubectl patch ingress workith-mail-ingress -n mail-system \
        -p '{"spec":{"rules":[{"host":"mail.company.com","http":{"paths":[{"path":"/","pathType":"Prefix","backend":{"service":{"name":"maintenance-page","port":{"number":80}}}}]}}]}}'

    echo "Maintenance mode enabled"
}

function disable_maintenance_mode() {
    echo "Disabling maintenance mode..."

    # 원래 서비스로 트래픽 복원
    kubectl patch ingress workith-mail-ingress -n mail-system \
        -p '{"spec":{"rules":[{"host":"mail.company.com","http":{"paths":[{"path":"/","pathType":"Prefix","backend":{"service":{"name":"workith-mail-service","port":{"number":80}}}}]}}]}}'

    # 유지보수 페이지 비활성화
    kubectl delete -f k8s/maintenance-page.yaml

    echo "Maintenance mode disabled"
}

function update_application() {
    echo "Starting application update..."

    # 현재 버전 백업
    kubectl get deployment workith-mail -n mail-system -o yaml > backup-deployment-$(date +%Y%m%d-%H%M%S).yaml

    # 새 버전 배포
    kubectl set image deployment/workith-mail workith-mail=workith/mail:${NEW_VERSION} -n mail-system

    # 롤아웃 상태 확인
    kubectl rollout status deployment/workith-mail -n mail-system --timeout=600s

    # 헬스체크 확인
    sleep 30
    kubectl exec -it workith-mail-0 -n mail-system -- curl -f http://localhost:8080/actuator/health

    echo "Application update completed"
}

function update_database() {
    echo "Starting database maintenance..."

    # 백업 생성
    ./backup-database.sh

    # 통계 정보 업데이트
    kubectl exec -it postgres-0 -n database -- psql -U postgres -d workith_mail -c "ANALYZE;"

    # 인덱스 재구성 (필요시)
    kubectl exec -it postgres-0 -n database -- psql -U postgres -d workith_mail -c "REINDEX DATABASE workith_mail;"

    # VACUUM 실행
    kubectl exec -it postgres-0 -n database -- psql -U postgres -d workith_mail -c "VACUUM ANALYZE;"

    echo "Database maintenance completed"
}

function security_updates() {
    echo "Applying security updates..."

    # 컨테이너 이미지 보안 스캔
    trivy image workith/mail:latest

    # Kubernetes 보안 정책 업데이트
    kubectl apply -f k8s/security-policies/

    # 네트워크 정책 검증
    kubectl get networkpolicies -n mail-system

    echo "Security updates completed"
}

# 메인 실행 로직
if [[ "$MAINTENANCE_MODE" == "true" ]]; then
    enable_maintenance_mode
fi

case "$UPDATE_TYPE" in
    "patch")
        update_application
        ;;
    "database")
        update_database
        ;;
    "security")
        security_updates
        ;;
    "full")
        update_application
        update_database
        security_updates
        ;;
    *)
        echo "Usage: $0 [true|false] [patch|database|security|full]"
        exit 1
        ;;
esac

if [[ "$MAINTENANCE_MODE" == "true" ]]; then
    read -p "Press Enter to disable maintenance mode..."
    disable_maintenance_mode
fi

echo "Maintenance completed successfully"
```

### 8.2 용량 관리

#### 용량 모니터링 스크립트

```bash
#!/bin/bash
# capacity-monitoring.sh

function check_database_size() {
    echo "=== Database Size Check ==="

    kubectl exec -it postgres-0 -n database -- psql -U postgres -d workith_mail -c "
    SELECT
        schemaname,
        tablename,
        pg_size_pretty(pg_total_relation_size(schemaname||'.'||tablename)) as size,
        pg_size_pretty(pg_relation_size(schemaname||'.'||tablename)) as table_size,
        pg_size_pretty(pg_total_relation_size(schemaname||'.'||tablename) - pg_relation_size(schemaname||'.'||tablename)) as index_size
    FROM pg_tables
    WHERE schemaname = 'public'
    ORDER BY pg_total_relation_size(schemaname||'.'||tablename) DESC;
    "
}

function check_storage_usage() {
    echo "=== Storage Usage Check ==="

    # PV 사용량 확인
    kubectl get pv | grep -E "(Bound|Available)"

    # 각 노드의 디스크 사용량
    for node in $(kubectl get nodes -o name); do
        echo "Node: $node"
        kubectl describe $node | grep -A 5 "Allocated resources"
    done
}

function predict_growth() {
    echo "=== Growth Prediction ==="

    # 지난 30일간 데이터 증가량 계산
    kubectl exec -it postgres-0 -n database -- psql -U postgres -d workith_mail -c "
    SELECT
        DATE_TRUNC('day', created_at) as date,
        COUNT(*) as daily_mails,
        SUM(LENGTH(content)) as content_size
    FROM mail
    WHERE created_at >= NOW() - INTERVAL '30 days'
    GROUP BY DATE_TRUNC('day', created_at)
    ORDER BY date DESC;
    "

    # 예상 용량 증가 계산 (간단한 선형 예측)
    echo "Based on current growth rate:"
    echo "- Estimated monthly growth: [calculated based on trends]"
    echo "- Recommended action: [scale up/archive/optimize]"
}

function cleanup_old_data() {
    echo "=== Data Cleanup ==="

    # 30일 이상 된 휴지통 메일 완전 삭제
    kubectl exec -it postgres-0 -n database -- psql -U postgres -d workith_mail -c "
    DELETE FROM mail
    WHERE status = 'DELETED'
    AND deleted_at < NOW() - INTERVAL '30 days';
    "

    # 1년 이상 된 로그 아카이브
    kubectl exec -it workith-mail-0 -n mail-system -- find /app/logs -name "*.log" -mtime +365 -exec gzip {} \;

    # 임시 파일 정리
    kubectl exec -it workith-mail-0 -n mail-system -- find /tmp -name "mail-temp-*" -mtime +1 -delete

    echo "Data cleanup completed"
}

# 메인 실행
check_database_size
check_storage_usage
predict_growth

# 정리 작업 실행 여부 확인
read -p "Do you want to run cleanup operations? (y/N): " cleanup
if [[ $cleanup == [yY] ]]; then
    cleanup_old_data
fi
```

이 배포 및 운영 가이드는 메일 시스템의 안정적인 운영을 위한 포괄적인 절차와 도구를 제공합니다. 지속적인 모니터링과 개선을 통해 최적의 서비스 품질을 유지할 수 있습니다.
