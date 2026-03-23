# throttle-network

Centralized bandwidth throttling for Kafka connections and Kubernetes workloads. Operators define bandwidth policies (absolute byte rates or percentage-based) and assign them to targets. Limits are applied dynamically via the Kafka Admin API and Kubernetes CNI bandwidth annotations, and can be changed at runtime through a REST API.

## Features

- Throttle Kafka producer/consumer bandwidth per client-id or user principal
- Throttle non-Kafka K8S workloads (Deployments, StatefulSets, DaemonSets, Pods) via CNI bandwidth annotations
- Set ingress and egress limits independently per target
- Express limits as absolute bytes/sec or as a percentage of declared cluster capacity
- Change all limits at runtime through the REST API -- no restarts needed
- Prometheus metrics endpoint with a pre-built Grafana dashboard
- Persistent configuration survives application restarts
- Helm chart for Kubernetes deployment

## Prerequisites

- Java 21
- Maven 3.9+
- Access to a Kafka cluster (for Kafka throttling)
- Access to a Kubernetes cluster (for K8S workload throttling)
- Kubernetes CNI plugin with bandwidth support (Calico, Cilium, Flannel with bandwidth plugin)

## Build

```bash
mvn clean package
```

## Run locally

```bash
# With default config (src/main/resources/application.yaml)
java -jar target/throttle-network-1.0-SNAPSHOT.jar

# With custom config
java -jar target/throttle-network-1.0-SNAPSHOT.jar /path/to/application.yaml
```

The API starts on port 8080 and the metrics endpoint on port 9090.

## Configuration

Configuration is loaded from a YAML file. See `src/main/resources/application.yaml` for defaults.

```yaml
server:
  port: 8080

kafka:
  bootstrap-servers: broker1:9092,broker2:9092
  security-protocol: SASL_SSL
  sasl-mechanism: PLAIN
  sasl-jaas-config: "org.apache.kafka.common.security.plain.PlainLoginModule required ..."

cluster:
  total-ingress-bandwidth-bytes-per-sec: 1073741824   # 1 GB/s
  total-egress-bandwidth-bytes-per-sec: 1073741824

monitor:
  polling-interval-seconds: 30

store:
  persistence-path: /var/throttle-network/config.json

metrics:
  enabled: true
  port: 9090
```

Environment variable overrides for container deployments:
- `METRICS_ENABLED` -- enable/disable the Prometheus metrics server
- `METRICS_PORT` -- port for the `/metrics` endpoint

## REST API

### Policies

| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/api/v1/policies` | List all policies |
| `GET` | `/api/v1/policies/{id}` | Get a policy |
| `POST` | `/api/v1/policies` | Create a policy |
| `PUT` | `/api/v1/policies/{id}` | Update a policy |
| `DELETE` | `/api/v1/policies/{id}` | Delete a policy |

#### Create a policy

```bash
curl -X POST http://localhost:8080/api/v1/policies \
  -H 'Content-Type: application/json' \
  -d '{
    "name": "standard",
    "ingressLimit": { "type": "ABSOLUTE", "value": 52428800 },
    "egressLimit": { "type": "PERCENTAGE", "value": 1500 },
    "description": "50 MB/s ingress, 15% of cluster egress"
  }'
```

### Targets

| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/api/v1/targets` | List all targets |
| `GET` | `/api/v1/targets/kafka` | List Kafka targets |
| `GET` | `/api/v1/targets/k8s` | List K8S workload targets |
| `POST` | `/api/v1/targets` | Register a target |
| `PUT` | `/api/v1/targets/{targetId}/policy` | Assign a policy to a target |
| `DELETE` | `/api/v1/targets/{targetId}` | Remove a target |

#### Register a Kafka target

```bash
curl -X POST http://localhost:8080/api/v1/targets \
  -H 'Content-Type: application/json' \
  -d '{
    "targetType": "KAFKA",
    "connectionId": "my-producer",
    "connectionType": "CLIENT_ID"
  }'
```

#### Register a K8S workload target

```bash
curl -X POST http://localhost:8080/api/v1/targets \
  -H 'Content-Type: application/json' \
  -d '{
    "targetType": "K8S_WORKLOAD",
    "namespace": "default",
    "name": "data-exporter",
    "kind": "DEPLOYMENT",
    "restartStrategy": "ROLLING"
  }'
```

#### Assign a policy

```bash
curl -X PUT http://localhost:8080/api/v1/targets/{targetId}/policy \
  -H 'Content-Type: application/json' \
  -d '{ "policyId": "{policyId}" }'
```

### Bandwidth

| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/api/v1/bandwidth` | All targets usage |
| `GET` | `/api/v1/bandwidth/kafka` | Kafka targets usage |
| `GET` | `/api/v1/bandwidth/k8s` | K8S targets usage |

### Cluster

| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/api/v1/cluster/capacity` | Get cluster capacity |
| `PUT` | `/api/v1/cluster/capacity` | Update cluster capacity (recalculates percentage-based policies) |
| `GET` | `/api/v1/health` | Health check |

## Kubernetes Deployment

A Helm chart is provided in `helm/throttle-network/`. See `helm/throttle-network/README.md` for full details.

```bash
helm install throttle-network helm/throttle-network \
  --set config.kafka.bootstrapServers=kafka:9092 \
  --set grafana.enabled=true \
  --set metrics.serviceMonitor.enabled=true
```

## Project Structure

```
src/main/java/com/bscllc/throttlenetwork/
├── App.java                    # Application entry point
├── config/                     # YAML configuration loading
├── domain/                     # Core domain model and policy engine
├── store/                      # Configuration persistence
├── kafka/                      # Kafka Admin Client integration
├── k8s/                        # Kubernetes API integration
├── dispatch/                   # Routes policies to target-specific applicators
├── monitor/                    # Bandwidth monitoring and Prometheus metrics
└── api/                        # REST controllers and DTOs
    ├── controller/
    └── dto/
```

Each package contains its own `README.md` with detailed documentation.

## Tests

```bash
mvn test
```

35 unit tests covering the domain model, policy engine, config store, dispatcher, and DTOs.

## Architecture

See `docs/architecture.md` for the full architecture document.
