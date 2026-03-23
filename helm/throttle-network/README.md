# throttle-network Helm Chart

Deploys throttle-network to a Kubernetes cluster with optional Prometheus metrics, Grafana dashboard, and RBAC configuration.

## Installation

```bash
helm install throttle-network ./helm/throttle-network \
  --namespace throttle-network \
  --create-namespace \
  --set config.kafka.bootstrapServers=my-kafka:9092
```

### With monitoring enabled

```bash
helm install throttle-network ./helm/throttle-network \
  --namespace throttle-network \
  --create-namespace \
  --set config.kafka.bootstrapServers=my-kafka:9092 \
  --set metrics.serviceMonitor.enabled=true \
  --set metrics.prometheusRule.enabled=true \
  --set grafana.enabled=true
```

### With namespaced RBAC (instead of ClusterRole)

```bash
helm install throttle-network ./helm/throttle-network \
  --set rbac.clusterWide=false \
  --set rbac.managedNamespaces='{default,data-platform,services}'
```

## Uninstall

```bash
helm uninstall throttle-network --namespace throttle-network
```

## Values Reference

### Image

| Key | Default | Description |
|-----|---------|-------------|
| `image.repository` | `throttle-network` | Container image repository |
| `image.tag` | `1.0-SNAPSHOT` | Image tag |
| `image.pullPolicy` | `IfNotPresent` | Image pull policy |
| `imagePullSecrets` | `[]` | Image pull secrets |

### Service

| Key | Default | Description |
|-----|---------|-------------|
| `service.type` | `ClusterIP` | Service type |
| `service.port` | `8080` | API port |

### RBAC

| Key | Default | Description |
|-----|---------|-------------|
| `serviceAccount.create` | `true` | Create a ServiceAccount |
| `serviceAccount.name` | `""` | Override ServiceAccount name |
| `rbac.create` | `true` | Create RBAC resources |
| `rbac.clusterWide` | `true` | Use ClusterRole (all namespaces) vs namespaced Roles |
| `rbac.managedNamespaces` | `[]` | Namespaces to create Roles in (when `clusterWide: false`) |

### Application Configuration

| Key | Default | Description |
|-----|---------|-------------|
| `config.server.port` | `8080` | HTTP server port |
| `config.kafka.bootstrapServers` | `kafka-broker:9092` | Kafka bootstrap servers |
| `config.kafka.securityProtocol` | `PLAINTEXT` | Kafka security protocol |
| `config.kafka.saslMechanism` | `""` | SASL mechanism |
| `config.kafka.saslJaasConfig` | `""` | SASL JAAS config string |
| `config.cluster.totalIngressBandwidthBytesPerSec` | `1073741824` | Cluster ingress capacity (1 GB/s) |
| `config.cluster.totalEgressBandwidthBytesPerSec` | `1073741824` | Cluster egress capacity (1 GB/s) |
| `config.monitor.pollingIntervalSeconds` | `30` | Bandwidth polling interval |
| `config.store.persistencePath` | `/data/config.json` | Config persistence file path |

### Persistence

| Key | Default | Description |
|-----|---------|-------------|
| `persistence.enabled` | `true` | Enable PVC for config persistence |
| `persistence.size` | `100Mi` | PVC size |
| `persistence.storageClass` | `""` | Storage class (empty = cluster default) |
| `persistence.accessMode` | `ReadWriteOnce` | PVC access mode |

### Resources

| Key | Default | Description |
|-----|---------|-------------|
| `resources.requests.cpu` | `100m` | CPU request |
| `resources.requests.memory` | `256Mi` | Memory request |
| `resources.limits.cpu` | `500m` | CPU limit |
| `resources.limits.memory` | `512Mi` | Memory limit |

### Autoscaling

| Key | Default | Description |
|-----|---------|-------------|
| `autoscaling.enabled` | `false` | Enable HPA |
| `autoscaling.minReplicas` | `1` | Minimum replicas |
| `autoscaling.maxReplicas` | `3` | Maximum replicas |
| `autoscaling.targetCPUUtilizationPercentage` | `80` | CPU target for scaling |

### Pod Disruption Budget

| Key | Default | Description |
|-----|---------|-------------|
| `podDisruptionBudget.enabled` | `false` | Enable PDB |
| `podDisruptionBudget.minAvailable` | `1` | Minimum available pods |

### Ingress

| Key | Default | Description |
|-----|---------|-------------|
| `ingress.enabled` | `false` | Enable Ingress |
| `ingress.className` | `""` | Ingress class |
| `ingress.annotations` | `{}` | Ingress annotations |
| `ingress.hosts` | `[{host: throttle-network.local, paths: [{path: /, pathType: Prefix}]}]` | Ingress host rules |
| `ingress.tls` | `[]` | TLS configuration |

### Metrics

| Key | Default | Description |
|-----|---------|-------------|
| `metrics.enabled` | `true` | Enable Prometheus metrics endpoint |
| `metrics.port` | `9090` | Metrics server port |
| `metrics.path` | `/metrics` | Metrics scrape path |

### ServiceMonitor (Prometheus Operator)

| Key | Default | Description |
|-----|---------|-------------|
| `metrics.serviceMonitor.enabled` | `false` | Create a ServiceMonitor |
| `metrics.serviceMonitor.namespace` | `""` | Namespace for the ServiceMonitor (empty = release namespace) |
| `metrics.serviceMonitor.interval` | `30s` | Scrape interval |
| `metrics.serviceMonitor.scrapeTimeout` | `10s` | Scrape timeout |
| `metrics.serviceMonitor.labels` | `{}` | Additional labels for the ServiceMonitor |

### PrometheusRule

| Key | Default | Description |
|-----|---------|-------------|
| `metrics.prometheusRule.enabled` | `false` | Create PrometheusRule alerts |
| `metrics.prometheusRule.namespace` | `""` | Namespace |
| `metrics.prometheusRule.labels` | `{}` | Additional labels |
| `metrics.prometheusRule.rules` | `[]` | Additional custom alert rules |

Built-in alerts (when enabled):
- **ThrottleNetworkHighIngressUtilization** -- fires when ingress usage ratio > 90% for 5 minutes
- **ThrottleNetworkHighEgressUtilization** -- fires when egress usage ratio > 90% for 5 minutes
- **ThrottleNetworkDown** -- fires when the app is unreachable for 2 minutes

### Grafana Dashboard

| Key | Default | Description |
|-----|---------|-------------|
| `grafana.enabled` | `false` | Create Grafana dashboard ConfigMap |
| `grafana.sidecarLabel` | `grafana_dashboard` | Label key for Grafana sidecar discovery |
| `grafana.sidecarLabelValue` | `"1"` | Label value for sidecar discovery |
| `grafana.folder` | `""` | Grafana folder name |

The dashboard includes:
- **Overview** -- policy and target counts
- **Ingress Bandwidth** -- configured limits, current usage, utilization ratio with threshold lines
- **Egress Bandwidth** -- same layout as ingress
- **Cluster Capacity** -- capacity stats, allocation ratio
- **API & Operations** -- request rate, apply errors, request duration p99

Dashboard variables:
- `datasource` -- Prometheus datasource selector
- `namespace` -- namespace filter

## Templates

| File | Created when |
|------|-------------|
| `deployment.yaml` | Always |
| `service.yaml` | Always |
| `serviceaccount.yaml` | `serviceAccount.create=true` |
| `configmap.yaml` | Always |
| `pvc.yaml` | `persistence.enabled=true` |
| `clusterrole.yaml` | `rbac.create=true` and `rbac.clusterWide=true` |
| `role.yaml` | `rbac.create=true` and `rbac.clusterWide=false` |
| `hpa.yaml` | `autoscaling.enabled=true` |
| `pdb.yaml` | `podDisruptionBudget.enabled=true` |
| `ingress.yaml` | `ingress.enabled=true` |
| `servicemonitor.yaml` | `metrics.enabled=true` and `metrics.serviceMonitor.enabled=true` |
| `prometheusrule.yaml` | `metrics.enabled=true` and `metrics.prometheusRule.enabled=true` |
| `grafana-dashboard.yaml` | `grafana.enabled=true` |
