# Throttle-Network Architecture

## Overview

Throttle-network is a Java application that controls network bandwidth for workloads in a Kubernetes cluster. It manages two categories of traffic:

1. **Kafka connections** — producer and consumer bandwidth quotas applied per client via the Kafka Admin API
2. **Non-Kafka applications** — general pod-level network bandwidth limits applied via Kubernetes pod annotations and the CNI bandwidth plugin

Operators can set ingress and egress limits independently for each target, expressed as either absolute byte rates or as a percentage of total available bandwidth. All limits are changeable at runtime through a REST API.

## Problem Statement

A Kubernetes cluster hosting Kafka alongside other services shares finite network capacity. Without centralized throttling, any workload — a runaway Kafka producer, a bulk data exporter, or an internal microservice doing large transfers — can saturate the network and degrade everything else.

The tools to throttle these two categories exist independently but lack a unified control plane:

- **Kafka** provides per-client quotas via `kafka-configs.sh`, but they are static and require manual intervention
- **Kubernetes** supports pod-level bandwidth limits via CNI bandwidth annotations (`kubernetes.io/ingress-bandwidth`, `kubernetes.io/egress-bandwidth`), but changing them requires pod restarts or direct API manipulation

Throttle-network provides a single management layer that:

- Provides a unified REST API for viewing and modifying bandwidth limits across both Kafka and non-Kafka workloads
- Supports both absolute (bytes/sec) and percentage-based limits
- Applies changes dynamically — Kafka quotas take effect immediately, pod annotations trigger rolling restarts when needed
- Tracks bandwidth allocation across all managed targets in the cluster

## Key Concepts

| Term | Definition |
|------|-----------|
| **Target** | Any throttled entity: a Kafka client connection or a K8S workload (pod, deployment, statefulset) |
| **Target Type** | `KAFKA` (Kafka client connection) or `K8S_WORKLOAD` (non-Kafka pod/deployment/statefulset) |
| **Connection** | A Kafka-specific target identified by a client-id, user principal, or both |
| **Workload** | A K8S-specific target identified by namespace, name, and resource kind (Deployment, StatefulSet, DaemonSet, or Pod) |
| **Ingress** | Data flowing *into* the target — producer writes for Kafka, inbound network traffic for pods |
| **Egress** | Data flowing *out of* the target — consumer fetches for Kafka, outbound network traffic for pods |
| **Bandwidth Limit** | A cap on data transfer rate, expressed as bytes/sec or a percentage of total available bandwidth |
| **Policy** | A named set of ingress and egress limits applied to one or more targets of any type |
| **Total Available Bandwidth** | The declared maximum network capacity for the cluster (or a subset), used as the denominator for percentage-based limits |

---

## Architecture Diagram

```
┌──────────────────────────────────────────────────────────────────────────┐
│                           Operator / Admin                               │
│                         (curl, UI, scripts)                              │
└─────────────────────────────┬────────────────────────────────────────────┘
                              │ HTTP REST
                              ▼
┌──────────────────────────────────────────────────────────────────────────┐
│                         throttle-network                                 │
│                                                                          │
│  ┌──────────────┐    ┌──────────────┐    ┌───────────────────────────┐   │
│  │   REST API   │───▶│   Policy     │───▶│   Throttle Dispatcher     │   │
│  │  Controller  │    │   Engine     │    │  (routes to correct       │   │
│  └──────────────┘    └──────┬───────┘    │   adapter by target type) │   │
│                             │            └─────┬──────────┬──────────┘   │
│                             ▼                  │          │              │
│                    ┌──────────────┐             │          │              │
│                    │ Config Store │             │          │              │
│                    │  (in-memory  │             ▼          ▼              │
│                    │   + persist) │    ┌────────────┐ ┌──────────────┐   │
│                    └──────────────┘    │   Kafka    │ │     K8S      │   │
│                                       │   Quota    │ │   Workload   │   │
│  ┌──────────────────────────────┐     │ Applicator │ │  Applicator  │   │
│  │     Bandwidth Monitor       │     └─────┬──────┘ └──────┬───────┘   │
│  │  (polls metrics from both   │           │               │           │
│  │   Kafka brokers and K8S     │           │               │           │
│  │   pod network stats)        │           │               │           │
│  └──────────────────────────────┘          │               │           │
│                                            │               │           │
└────────────────────────────────────────────┼───────────────┼───────────┘
                                             │               │
                              ┌──────────────┘               └────────────┐
                              ▼                                           ▼
                   ┌─────────────────────┐                 ┌──────────────────────┐
                   │   Kafka Cluster      │                 │   K8S API Server      │
                   │  (broker quota APIs) │                 │  (pod annotations,    │
                   └─────────────────────┘                 │   rollout restarts)   │
                                                           └──────────────────────┘
```

---

## Components

### 1. REST API Controller

**Responsibility:** Accepts operator requests to view, create, update, and delete bandwidth policies and target throttle configurations for both Kafka connections and K8S workloads.

**Endpoints:**

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/v1/policies` | List all bandwidth policies |
| GET | `/api/v1/policies/{id}` | Get a specific policy |
| POST | `/api/v1/policies` | Create a new policy |
| PUT | `/api/v1/policies/{id}` | Update an existing policy |
| DELETE | `/api/v1/policies/{id}` | Remove a policy |
| GET | `/api/v1/targets` | List all targets (Kafka and K8S) and their assigned policies |
| GET | `/api/v1/targets/kafka` | List Kafka connection targets only |
| GET | `/api/v1/targets/k8s` | List K8S workload targets only |
| POST | `/api/v1/targets` | Register a new target (Kafka connection or K8S workload) |
| PUT | `/api/v1/targets/{targetId}/policy` | Assign or change a target's policy |
| DELETE | `/api/v1/targets/{targetId}` | Remove a target and its throttle |
| GET | `/api/v1/bandwidth` | Get current bandwidth usage across all targets |
| GET | `/api/v1/bandwidth/kafka` | Bandwidth usage for Kafka targets only |
| GET | `/api/v1/bandwidth/k8s` | Bandwidth usage for K8S workload targets only |
| PUT | `/api/v1/cluster/capacity` | Set total available bandwidth for the cluster |
| GET | `/api/v1/health` | Health check |

**Key behaviors:**
- Validates that percentage-based limits do not exceed 100% in aggregate across targets
- Returns 409 Conflict if a policy change would cause over-commitment
- All mutations are applied immediately — Kafka quota changes propagate within seconds; K8S annotation changes may trigger a rolling restart

---

### 2. Policy Engine

**Responsibility:** The core domain logic. Evaluates bandwidth policies and resolves them into concrete byte-rate values. Policies are target-type-agnostic — the same policy can be applied to a Kafka connection or a K8S workload.

**Capabilities:**
- **Absolute limits:** A policy specifies a fixed rate, e.g., `ingress: 10MB/s`, `egress: 5MB/s`
- **Percentage limits:** A policy specifies a share of total available bandwidth, e.g., `ingress: 25%`, `egress: 10%`. The engine resolves these against the declared cluster capacity
- **Per-direction configuration:** Ingress and egress limits are independent within a policy. A target can have `ingress: 50MB/s` and `egress: 10%`
- **Validation:** Rejects policies with negative values, percentages > 100%, or conflicting limit types within a single direction

**Domain model:**

```
Policy
├── id: String
├── name: String
├── ingressLimit: BandwidthLimit
├── egressLimit: BandwidthLimit
└── description: String

BandwidthLimit
├── type: ABSOLUTE | PERCENTAGE
├── value: long          // bytes/sec for ABSOLUTE, basis points for PERCENTAGE (2500 = 25.00%)
└── resolved: long       // computed bytes/sec (filled in by engine for PERCENTAGE types)

Target (sealed interface)
├── targetId: String
├── targetType: KAFKA | K8S_WORKLOAD
├── policyId: String
├── effectiveIngressRate: long   // bytes/sec actually applied
└── effectiveEgressRate: long    // bytes/sec actually applied

KafkaTarget extends Target
├── connectionId: String         // Kafka client-id or user principal
└── connectionType: CLIENT_ID | USER

K8sWorkloadTarget extends Target
├── namespace: String
├── name: String
├── kind: DEPLOYMENT | STATEFULSET | DAEMONSET | POD
└── restartStrategy: ROLLING | NONE
```

---

### 3. Config Store

**Responsibility:** Persists policies and target-to-policy mappings so they survive application restarts.

**Design:**
- In-memory map for fast reads during policy resolution
- Backed by a persistent store on disk (JSON file) or an external store (to be decided later)
- On startup, loads persisted configuration and reconciles it with current Kafka broker state and K8S pod annotations
- Write-through: every mutation writes to the persistent store before acknowledging the REST call

**Considerations for future evolution:**
- Could be backed by a database, etcd, or K8S ConfigMap if the deployment requires HA or shared state across multiple throttle-network instances

---

### 4. Throttle Dispatcher

**Responsibility:** Routes resolved policy changes to the correct applicator based on the target type. This component decouples the Policy Engine from the enforcement mechanisms.

**How it works:**
1. Receives a `Target` with resolved byte rates from the Policy Engine
2. Inspects `target.targetType`
3. Delegates to `KafkaQuotaApplicator` for `KAFKA` targets or `K8sWorkloadApplicator` for `K8S_WORKLOAD` targets
4. Aggregates success/failure results and returns them to the caller

---

### 5. Kafka Quota Applicator

**Responsibility:** Translates resolved policies into Kafka quota configurations and applies them to the Kafka cluster using the Admin Client API.

**How it works:**
1. Receives a `KafkaTarget` with resolved byte rates
2. Constructs a Kafka `ClientQuotaAlteration` specifying `producer_byte_rate` (ingress) and `consumer_byte_rate` (egress) for the target client-id or user
3. Calls `AdminClient.alterClientQuotas()` to apply the change
4. Confirms the quota was applied by reading it back via `AdminClient.describeClientQuotas()`

**Error handling:**
- Retries transient Kafka admin errors (broker not available, timeout) with exponential backoff
- Logs and raises alerts for persistent failures
- Does not partially apply — if either ingress or egress quota fails, the entire change is rolled back

---

### 6. K8S Workload Applicator

**Responsibility:** Applies bandwidth limits to non-Kafka pods by setting CNI bandwidth annotations on K8S workloads via the Kubernetes API.

**How it works:**
1. Receives a `K8sWorkloadTarget` with resolved byte rates
2. Patches the target workload's pod template with bandwidth annotations:
   - `kubernetes.io/ingress-bandwidth: "<rate>"` (e.g., `"50M"`)
   - `kubernetes.io/egress-bandwidth: "<rate>"` (e.g., `"10M"`)
3. For Deployments/StatefulSets/DaemonSets: the annotation change on the pod template triggers a rolling restart automatically (K8S treats it as a spec change)
4. For standalone Pods: annotations are patched directly, but take effect only if the CNI plugin supports hot-reconfiguration; otherwise, the pod must be manually restarted

**Restart strategy:**
- `ROLLING` (default for Deployments/StatefulSets): allows K8S to roll pods gracefully. The applicator monitors rollout status and reports completion
- `NONE` (for Pods or when the operator wants to defer restart): applies the annotation but does not force a restart. The new limit takes effect on next pod creation

**Prerequisites:**
- The cluster's CNI plugin must support the bandwidth plugin (most CNI implementations do: Calico, Cilium, Flannel with bandwidth plugin enabled)
- throttle-network must have RBAC permissions to patch Deployments, StatefulSets, DaemonSets, and Pods in the target namespaces

**Error handling:**
- Returns clear errors if the target workload does not exist or if RBAC permissions are insufficient
- Monitors rollout progress for Deployments/StatefulSets and reports if a rollout stalls

---

### 7. Kafka Admin Client Adapter

**Responsibility:** Encapsulates all interaction with the Kafka cluster's Admin API. This is the only component that holds a direct dependency on Kafka client libraries.

**Operations:**
- `applyQuota(connectionId, connectionType, ingressBytesPerSec, egressBytesPerSec)` — sets quotas
- `removeQuota(connectionId, connectionType)` — removes quotas
- `describeQuotas(filter)` — reads current quotas from the cluster
- `describeBrokerConfigs()` — reads broker network capacity metrics

**Configuration:**
- Bootstrap servers
- Authentication (SASL/SSL) credentials
- Admin client timeout and retry settings

---

### 8. K8S Client Adapter

**Responsibility:** Encapsulates all interaction with the Kubernetes API server. This is the only component that holds a direct dependency on the Kubernetes client library.

**Operations:**
- `patchPodTemplateAnnotations(namespace, name, kind, annotations)` — patches bandwidth annotations on a workload's pod template
- `patchPodAnnotations(namespace, name, annotations)` — patches annotations directly on a standalone pod
- `getWorkload(namespace, name, kind)` — reads current workload state and annotations
- `watchRolloutStatus(namespace, name, kind)` — monitors rollout progress after an annotation change
- `listPods(namespace, labelSelector)` — lists pods for a workload to read per-pod network metrics

**Configuration:**
- Kubeconfig path or in-cluster service account (auto-detected when running inside K8S)
- Target namespaces (can be restricted via configuration or RBAC)

---

### 9. Bandwidth Monitor

**Responsibility:** Periodically polls metrics from both Kafka brokers and K8S pods to observe actual bandwidth usage and compare it against configured limits.

**Kafka metrics (via broker JMX or metrics endpoint):**
- Actual producer byte rate per client-id/user
- Actual consumer byte rate per client-id/user
- Total broker network throughput

**K8S pod metrics (via metrics-server, cAdvisor, or CNI stats):**
- Per-pod network receive bytes/sec (ingress)
- Per-pod network transmit bytes/sec (egress)
- Aggregated per-workload rates (sum across pods in a Deployment/StatefulSet)

**Outputs:**
- Feeds the `GET /api/v1/bandwidth` endpoint with current usage data for all targets
- Emits warnings when a target consistently hits its throttle limit
- Emits warnings when actual usage is far below the allocated limit

**Polling interval:** Configurable, default 30 seconds.

---

## Configuration

The application itself is configured via a YAML file at startup:

```yaml
server:
  port: 8080

kafka:
  bootstrap-servers: broker1:9092,broker2:9092,broker3:9092
  security-protocol: SASL_SSL
  sasl-mechanism: PLAIN
  sasl-jaas-config: "..."

kubernetes:
  # omit for in-cluster auto-detection
  kubeconfig-path: ~/.kube/config
  # namespaces this instance is allowed to manage (empty = all)
  managed-namespaces:
    - default
    - data-platform
    - services

cluster:
  total-ingress-bandwidth-bytes-per-sec: 1073741824   # 1 GB/s
  total-egress-bandwidth-bytes-per-sec: 1073741824    # 1 GB/s

monitor:
  polling-interval-seconds: 30

store:
  persistence-path: /var/throttle-network/config.json
```

- `cluster.total-*-bandwidth-bytes-per-sec` defines the denominator for percentage-based policies. These can also be updated at runtime via the REST API (`PUT /api/v1/cluster/capacity`).
- `kubernetes.managed-namespaces` restricts which namespaces throttle-network can patch. If empty, all namespaces are eligible (subject to RBAC).

---

## Request Flow: Operator Changes a Kafka Target's Bandwidth Limit

```
1. Operator sends PUT /api/v1/policies/{id}
   Body: { "ingressLimit": { "type": "ABSOLUTE", "value": 52428800 },
           "egressLimit": { "type": "PERCENTAGE", "value": 1500 } }

2. REST API Controller validates the request structure

3. Policy Engine:
   a. Loads current cluster capacity from Config Store
   b. Resolves the egress percentage: 15% of 1GB/s = 157,286,400 bytes/sec
   c. Validates no over-commitment across all targets using this policy
   d. Updates the policy in Config Store (write-through)

4. Throttle Dispatcher:
   a. Finds all targets assigned to this policy
   b. For Kafka targets → delegates to Kafka Quota Applicator:
      - Sets producer_byte_rate = 52,428,800
      - Sets consumer_byte_rate = 157,286,400
      - Verifies each quota was applied
   c. For K8S targets → delegates to K8S Workload Applicator:
      - Patches pod template annotations
      - Monitors rolling restart if applicable

5. REST API Controller returns 200 OK with the updated policy
```

---

## Request Flow: Operator Throttles a Non-Kafka K8S Workload

```
1. Operator registers a K8S workload as a target:
   POST /api/v1/targets
   Body: { "targetType": "K8S_WORKLOAD",
           "namespace": "services",
           "name": "data-exporter",
           "kind": "DEPLOYMENT",
           "restartStrategy": "ROLLING" }

2. Operator assigns a policy to the target:
   PUT /api/v1/targets/{targetId}/policy
   Body: { "policyId": "restricted-egress" }

3. Policy Engine resolves the policy limits into byte rates

4. Throttle Dispatcher → K8S Workload Applicator:
   a. Patches the data-exporter Deployment's pod template:
      metadata.annotations:
        kubernetes.io/ingress-bandwidth: "50M"
        kubernetes.io/egress-bandwidth: "10M"
   b. K8S detects the pod template change and begins a rolling restart
   c. Applicator monitors rollout status until complete

5. REST API Controller returns 200 OK with the target and effective rates
```

---

## Request Flow: Percentage Recalculation on Capacity Change

```
1. Operator sends PUT /api/v1/cluster/capacity
   Body: { "totalIngressBytesPerSec": 2147483648, "totalEgressBytesPerSec": 2147483648 }

2. Config Store updates the cluster capacity values

3. Policy Engine:
   a. Finds all policies with PERCENTAGE-type limits
   b. Recalculates resolved byte rates against the new capacity
   c. Validates no over-commitment

4. Throttle Dispatcher:
   a. Applies updated rates to all affected targets via their respective applicators
   b. Kafka targets: quotas updated immediately
   c. K8S targets: annotations patched, rolling restarts triggered where configured

5. Returns 200 OK
```

---

## Error Handling Strategy

| Scenario | Behavior |
|----------|----------|
| Kafka broker unreachable | Retry with exponential backoff (max 3 attempts). Return 503 to operator. Policy is saved in Config Store and will be retried on next reconciliation cycle. |
| K8S API server unreachable | Retry with exponential backoff (max 3 attempts). Return 503. Policy is saved and reconciled later. |
| K8S workload not found | Return 404. If the workload existed previously and was deleted, mark the target as orphaned. |
| K8S rollout stalled | Report warning after configurable timeout (default 5 minutes). Do not auto-rollback — the operator decides. |
| K8S RBAC insufficient | Return 403 with details on which permission is missing and the target namespace/resource. |
| CNI bandwidth plugin not available | Return 502 with a message that the cluster's CNI does not support bandwidth annotations. |
| Over-commitment detected | Return 409 Conflict with details on which targets would exceed capacity. No changes applied. |
| Invalid policy values | Return 400 Bad Request with validation errors. |
| Partial application failure (mixed targets) | Kafka and K8S targets are applied independently. If one type fails, the other still applies. Response includes per-target status so the operator knows what succeeded and what didn't. |
| Application restart | On startup, load Config Store and reconcile all policies against live Kafka quotas and K8S workload annotations. Apply any that are out of sync. |

---

## Package Structure

```
com.bscllc.throttlenetwork
├── api/                    # REST controllers and DTOs
│   ├── PolicyController
│   ├── TargetController
│   ├── BandwidthController
│   └── dto/
│       ├── PolicyRequest
│       ├── PolicyResponse
│       ├── TargetRequest
│       ├── TargetResponse
│       └── BandwidthUsageResponse
├── domain/                 # Core domain model and logic
│   ├── Policy
│   ├── BandwidthLimit
│   ├── BandwidthLimitType
│   ├── Target
│   ├── KafkaTarget
│   ├── K8sWorkloadTarget
│   ├── WorkloadKind
│   ├── RestartStrategy
│   └── PolicyEngine
├── dispatch/               # Routing to target-specific applicators
│   └── ThrottleDispatcher
├── store/                  # Configuration persistence
│   ├── ConfigStore
│   └── FileConfigStore
├── kafka/                  # Kafka Admin Client integration
│   ├── KafkaAdminAdapter
│   └── KafkaQuotaApplicator
├── k8s/                    # Kubernetes API integration
│   ├── K8sClientAdapter
│   └── K8sWorkloadApplicator
├── monitor/                # Bandwidth usage monitoring
│   └── BandwidthMonitor
└── config/                 # Application configuration
    └── AppConfig
```

---

## Technology Decisions

| Concern | Choice | Rationale |
|---------|--------|-----------|
| HTTP server | To be selected (candidates: Javalin, Helidon SE, Jetty) | Lightweight, no-framework approach aligned with Java 21 |
| Kafka client | `org.apache.kafka:kafka-clients` | Official client library, required for AdminClient quota APIs |
| K8S client | `io.fabric8:kubernetes-client` | Mature, well-documented Java client for the Kubernetes API |
| JSON serialization | Jackson | Industry standard, well-supported |
| Configuration format | YAML (SnakeYAML) | Human-readable, widely used for server configs |
| Persistence | JSON file (initially) | Simple, no external dependencies. Can be swapped later |
| Metrics | Micrometer (optional) | If observability integration is needed |

---

## RBAC Requirements

When deployed inside K8S, throttle-network needs a ServiceAccount with the following permissions:

```yaml
apiVersion: rbac.authorization.k8s.io/v1
kind: ClusterRole
metadata:
  name: throttle-network
rules:
  - apiGroups: ["apps"]
    resources: ["deployments", "statefulsets", "daemonsets"]
    verbs: ["get", "list", "patch"]
  - apiGroups: [""]
    resources: ["pods"]
    verbs: ["get", "list", "patch"]
  - apiGroups: ["apps"]
    resources: ["deployments/status", "statefulsets/status", "daemonsets/status"]
    verbs: ["get", "watch"]
```

If `managed-namespaces` is configured, a namespaced `Role` + `RoleBinding` per namespace can be used instead of a `ClusterRole`.

---

## Future Considerations

- **Multi-instance coordination:** If multiple throttle-network instances manage the same cluster, a distributed Config Store (database, etcd) would be needed to avoid conflicting quota changes
- **Webhook/event notifications:** Push notifications when throttle limits are hit or policies change
- **Audit log:** Record who changed what policy and when
- **Topic-level granularity:** Kafka quotas are per-client, not per-topic. Topic-level throttling would require a proxy layer
- **CRD-based configuration:** Expose policies and targets as K8S Custom Resources for GitOps workflows
- **Service mesh integration:** For clusters using Istio/Envoy, throttle-network could configure Envoy rate limits as an alternative to CNI annotations, enabling L7-aware throttling
- **Auto-discovery:** Automatically detect new K8S workloads via namespace watches and apply default policies
