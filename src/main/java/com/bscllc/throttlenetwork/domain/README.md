# domain

Core domain model and business logic. This package has no dependencies on external systems (Kafka, Kubernetes, HTTP) -- it is pure Java.

## Classes

### Enums

| Enum | Values | Purpose |
|------|--------|---------|
| `BandwidthLimitType` | `ABSOLUTE`, `PERCENTAGE` | How a bandwidth limit is expressed |
| `TargetType` | `KAFKA`, `K8S_WORKLOAD` | Category of throttled entity |
| `ConnectionType` | `CLIENT_ID`, `USER` | Kafka client identifier type |
| `WorkloadKind` | `DEPLOYMENT`, `STATEFULSET`, `DAEMONSET`, `POD` | Kubernetes resource kind |
| `RestartStrategy` | `ROLLING`, `NONE` | How K8S workload restarts are handled after annotation changes |

### BandwidthLimit

Represents a single-direction bandwidth cap.

- `type` -- `ABSOLUTE` (value is bytes/sec) or `PERCENTAGE` (value is basis points, e.g. 2500 = 25.00%)
- `value` -- the raw limit value
- `resolved` -- for `PERCENTAGE` types, the computed bytes/sec after resolution against cluster capacity
- `effectiveRate()` -- returns `value` for absolute limits, `resolved` for percentage limits
- `validate()` -- rejects negative values, null types, percentages over 100%

### Policy

A named pair of ingress and egress `BandwidthLimit`s. Policies are target-type-agnostic -- the same policy can be applied to a Kafka connection or a K8S workload.

- `id` -- auto-generated UUID
- `name` -- human-readable identifier
- `ingressLimit`, `egressLimit` -- independent `BandwidthLimit` instances
- `validate()` -- validates name is non-blank and both limits are valid

### Target (sealed interface)

The base type for all throttled entities. Sealed to `KafkaTarget` and `K8sWorkloadTarget`.

Uses Jackson `@JsonTypeInfo`/`@JsonSubTypes` for polymorphic serialization.

| Method | Description |
|--------|-------------|
| `getTargetId()` | Unique identifier (UUID) |
| `getTargetType()` | `KAFKA` or `K8S_WORKLOAD` |
| `getPolicyId()` | Currently assigned policy, or null |
| `getEffectiveIngressRate()` | Resolved ingress rate in bytes/sec |
| `getEffectiveEgressRate()` | Resolved egress rate in bytes/sec |

### KafkaTarget

A Kafka client connection identified by `connectionId` and `connectionType` (CLIENT_ID or USER).

### K8sWorkloadTarget

A Kubernetes workload identified by `namespace`, `name`, and `kind`. Includes a `restartStrategy` that controls whether annotation changes trigger rolling restarts.

### ClusterCapacity

Declares the total available ingress and egress bandwidth for the cluster. Used as the denominator when resolving percentage-based policies.

### BandwidthUsage

A point-in-time snapshot of a target's actual bandwidth consumption compared to its configured limits. Populated by the `BandwidthMonitor`.

### PolicyEngine

The central business logic coordinator. Depends only on `ConfigStore`.

| Method | Description |
|--------|-------------|
| `createPolicy(policy)` | Validates, resolves percentages, persists |
| `updatePolicy(id, policy)` | Replaces an existing policy |
| `deletePolicy(id)` | Removes a policy (fails if targets are still assigned) |
| `assignPolicy(targetId, policyId)` | Resolves the policy and sets effective rates on the target |
| `recalculatePercentagePolicies()` | Re-resolves all percentage-based policies (called after capacity changes) |
| `resolvePercentage(basisPoints, totalCapacity)` | Static helper: `(total * basisPoints) / 10000` |

## Testing

Tests are in `src/test/java/com/bscllc/throttlenetwork/domain/`:
- `BandwidthLimitTest` -- validation, effective rate calculation
- `PolicyTest` -- validation, ID generation
- `PolicyEngineTest` -- CRUD, percentage resolution, recalculation, assignment
- `TargetRequestTest` -- DTO-to-domain conversion
