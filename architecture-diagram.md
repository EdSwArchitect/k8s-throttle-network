# throttle-network Architecture Diagram

## Centralized Bandwidth Throttling Control Plane

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                          throttle-network                                       │
│                  Centralized Bandwidth Throttling Control Plane                  │
├─────────────────────────────────────────────────────────────────────────────────┤
│                                                                                 │
│  ┌─────────────────────────── HTTP Layer ───────────────────────────┐           │
│  │  Javalin Server (:8080)                                         │           │
│  │                                                                  │           │
│  │  ┌────────────────┐ ┌────────────────┐ ┌──────────────────────┐ │           │
│  │  │ PolicyController│ │TargetController│ │ ClusterController    │ │           │
│  │  │                │ │                │ │                      │ │           │
│  │  │ POST /policies │ │ POST /targets  │ │ GET  /cluster/capacity│ │           │
│  │  │ GET  /policies │ │ GET  /targets  │ │ PUT  /cluster/capacity│ │           │
│  │  │ PUT  /policies │ │ PUT  /targets/ │ │ GET  /health         │ │           │
│  │  │ DELETE /policies│ │   {id}/policy  │ │                      │ │           │
│  │  │                │ │ DELETE /targets│ │                      │ │           │
│  │  └───────┬────────┘ └───────┬────────┘ └──────────┬───────────┘ │           │
│  │          │                  │                      │             │           │
│  │  ┌───────────────────┐                                          │           │
│  │  │BandwidthController│  All endpoints under /api/v1/*           │           │
│  │  │ GET /bandwidth    │                                          │           │
│  │  │ GET /bandwidth/k8s│                                          │           │
│  │  │ GET /bandwidth/   │                                          │           │
│  │  │     kafka         │                                          │           │
│  │  └───────┬───────────┘                                          │           │
│  └──────────┼──────────────────┼──────────────────────┼────────────┘           │
│             │                  │                      │                         │
│             ▼                  ▼                      ▼                         │
│  ┌──────────────────────────────────────────────────────────────────┐           │
│  │                       Policy Engine                              │           │
│  │                                                                  │           │
│  │  • Create / Update / Delete policies                             │           │
│  │  • Assign policies to targets                                    │           │
│  │  • Resolve PERCENTAGE → absolute bytes/sec using ClusterCapacity │           │
│  │  • Recalculate all % policies on capacity change                 │           │
│  │  • Validate constraints (no negatives, % ≤ 100%)                 │           │
│  └──────────────────────┬───────────────────────────────────────────┘           │
│                         │                                                       │
│          ┌──────────────┼──────────────┐                                        │
│          ▼              ▼              ▼                                        │
│  ┌──────────────┐ ┌──────────┐ ┌──────────────────┐                            │
│  │   Policy     │ │  Target  │ │ ClusterCapacity   │                            │
│  │              │ │ (sealed) │ │                    │                            │
│  │ - id         │ │          │ │ - totalIngress     │                            │
│  │ - name       │ │  ┌──────┐│ │   BytesPerSec     │                            │
│  │ - ingress:   │ │  │Kafka ││ │ - totalEgress      │                            │
│  │   Bandwidth  │ │  │Target││ │   BytesPerSec     │                            │
│  │   Limit      │ │  └──────┘│ └──────────────────┘                            │
│  │ - egress:    │ │  ┌──────┐│                                                  │
│  │   Bandwidth  │ │  │ K8s  ││                                                  │
│  │   Limit      │ │  │Target││                                                  │
│  └──────────────┘ │  └──────┘│                                                  │
│                   └──────────┘                                                  │
│                         │                                                       │
│                         ▼                                                       │
│  ┌──────────────────────────────────────────────────────────────────┐           │
│  │                    Throttle Dispatcher                           │           │
│  │           Routes targets to type-specific applicators            │           │
│  └────────────────────┬─────────────────────┬──────────────────────┘           │
│                       │                     │                                   │
│          ┌────────────▼──────────┐  ┌───────▼───────────────────┐              │
│          │ KafkaQuotaApplicator  │  │ K8sWorkloadApplicator     │              │
│          │                       │  │                           │              │
│          │ • Retry 3x w/ backoff │  │ • Verify workload exists  │              │
│          │ • Set producer/consumer│  │ • Patch pod annotations   │              │
│          │   byte_rate quotas    │  │ • Trigger rolling restart  │              │
│          └────────────┬──────────┘  └───────┬───────────────────┘              │
│                       │                     │                                   │
│          ┌────────────▼──────────┐  ┌───────▼───────────────────┐              │
│          │  KafkaAdminAdapter    │  │  K8sClientAdapter          │              │
│          │  (kafka-clients 3.9)  │  │  (fabric8 7.0.1)          │              │
│          └────────────┬──────────┘  └───────┬───────────────────┘              │
│                       │                     │                                   │
├───────────────────────┼─────────────────────┼───────────────────────────────────┤
│                       │                     │                                   │
│  ┌────────────────────┼─────────────────────┼──────────────────┐               │
│  │              Config Store (Interface)                        │               │
│  │                                                              │               │
│  │  ┌──────────────────────────────────────────────────────┐   │               │
│  │  │ FileConfigStore                                      │   │               │
│  │  │ • ConcurrentHashMap (in-memory) + JSON file (disk)   │   │               │
│  │  │ • Write-through on every mutation                    │   │               │
│  │  │ • Loads from disk on startup                         │   │               │
│  │  └──────────────────────────────────────────────────────┘   │               │
│  └─────────────────────────────────────────────────────────────┘               │
│                                                                                 │
│  ┌─────────────────────── Observability ───────────────────────┐               │
│  │                                                              │               │
│  │  BandwidthMonitor          MetricsServer (:9090)            │               │
│  │  • Polls usage per target  • Prometheus /metrics endpoint   │               │
│  │  • Configurable interval   • Micrometer registry            │               │
│  └──────────────────────────────────────────────────────────────┘               │
│                                                                                 │
└─────────────────────────────────────────────────────────────────────────────────┘
                        │                     │
                        ▼                     ▼
              ┌─────────────────┐   ┌──────────────────┐
              │  Kafka Cluster  │   │  K8S API Server   │
              │                 │   │                    │
              │ alterClient     │   │ PATCH annotations: │
              │ Quotas()        │   │ • ingress-bandwidth│
              │ • producer_     │   │ • egress-bandwidth │
              │   byte_rate     │   │                    │
              │ • consumer_     │   │ Workload kinds:    │
              │   byte_rate     │   │ • Deployment       │
              └─────────────────┘   │ • StatefulSet      │
                                    │ • DaemonSet        │
                                    │ • Pod              │
                                    └──────────────────┘
```

## Key Data Flow

```
Operator Request → REST Controller → PolicyEngine → ConfigStore (persist)
                                          │
                                          ▼
                                   ThrottleDispatcher
                                     ╱           ╲
                          KafkaQuota              K8sWorkload
                          Applicator              Applicator
                              │                       │
                       KafkaAdmin              K8sClient
                        Adapter                 Adapter
                              │                       │
                        Kafka Cluster          K8S API Server
```

## Design Highlights

- **Sealed `Target` interface** constrains implementations to `KafkaTarget` and `K8sWorkloadTarget`
- **Strategy pattern** in `ThrottleDispatcher` routes to the correct applicator by target type
- **Adapter pattern** isolates external API dependencies (Kafka Admin, K8S fabric8)
- **Write-through cache** in `FileConfigStore` — ConcurrentHashMap for reads, JSON file for durability
- **Percentage resolution** — policies can express limits as basis points (10000 = 100%) of cluster capacity, automatically recalculated when capacity changes
- **Java 21** with records for DTOs, sealed interfaces for type safety
