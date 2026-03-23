# api

REST API layer built on Javalin. Exposes HTTP endpoints for operators to manage policies, targets, bandwidth usage, and cluster capacity.

## Controllers

### PolicyController

Manages bandwidth policies.

| Method | Path | Handler | Description |
|--------|------|---------|-------------|
| `GET` | `/api/v1/policies` | `listPolicies` | Returns all policies |
| `GET` | `/api/v1/policies/{id}` | `getPolicy` | Returns a specific policy or 404 |
| `POST` | `/api/v1/policies` | `createPolicy` | Validates and creates a policy. Returns 201 on success, 400 on validation failure |
| `PUT` | `/api/v1/policies/{id}` | `updatePolicy` | Updates a policy and re-applies limits to all assigned targets. Returns 404 if not found |
| `DELETE` | `/api/v1/policies/{id}` | `deletePolicy` | Deletes a policy. Returns 409 if targets are still assigned, 404 if not found |

On policy update, the controller:
1. Calls `PolicyEngine.updatePolicy()` to validate and persist
2. Finds all targets assigned to the policy
3. Updates their effective rates
4. Dispatches the changes to the appropriate applicators via `ThrottleDispatcher`

### TargetController

Manages throttle targets (Kafka connections and K8S workloads).

| Method | Path | Handler | Description |
|--------|------|---------|-------------|
| `GET` | `/api/v1/targets` | `listTargets` | Returns all targets |
| `GET` | `/api/v1/targets/kafka` | `listKafkaTargets` | Kafka targets only |
| `GET` | `/api/v1/targets/k8s` | `listK8sTargets` | K8S workload targets only |
| `POST` | `/api/v1/targets` | `createTarget` | Registers a new target. Returns 201 |
| `PUT` | `/api/v1/targets/{targetId}/policy` | `assignPolicy` | Assigns a policy and applies the throttle. Returns 503 if apply fails |
| `DELETE` | `/api/v1/targets/{targetId}` | `deleteTarget` | Removes the throttle and deletes the target |

On target deletion, the controller attempts to remove the throttle from the external system (Kafka/K8S) before deleting the target from the store. Removal failures are logged but do not block deletion.

### BandwidthController

Read-only endpoints for current bandwidth usage data.

| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/api/v1/bandwidth` | Usage for all targets |
| `GET` | `/api/v1/bandwidth/kafka` | Usage for Kafka targets |
| `GET` | `/api/v1/bandwidth/k8s` | Usage for K8S targets |

### ClusterController

Manages cluster capacity and provides the health endpoint.

| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/api/v1/cluster/capacity` | Returns current cluster capacity |
| `PUT` | `/api/v1/cluster/capacity` | Updates capacity and recalculates all percentage-based policies |
| `GET` | `/api/v1/health` | Returns `{"status": "UP"}` |

On capacity update, the controller:
1. Validates that both values are positive
2. Saves the new capacity
3. Calls `PolicyEngine.recalculatePercentagePolicies()` to re-resolve all percentage limits
4. Dispatches updated rates to all affected targets

## DTOs

All DTOs are Java records in the `dto` subpackage.

| Record | Usage |
|--------|-------|
| `PolicyRequest` | Body for `POST`/`PUT` `/api/v1/policies` |
| `PolicyResponse` | Response for policy endpoints. Has `from(Policy)` factory method |
| `TargetRequest` | Body for `POST /api/v1/targets`. Has `toTarget()` method that builds the correct `Target` subtype |
| `TargetResponse` | Response for target endpoints. Has `from(Target)` factory method using pattern matching on the sealed interface |
| `PolicyAssignmentRequest` | Body for `PUT /api/v1/targets/{id}/policy` |
| `ClusterCapacityRequest` | Body for `PUT /api/v1/cluster/capacity` |
| `ErrorResponse` | Standard error response with `status` and `message` |

## Error handling

- Validation errors return **400**
- Not-found errors return **404**
- Conflict errors (e.g., deleting a policy with assigned targets) return **409**
- External system failures (Kafka/K8S unreachable) return **503**
- Unhandled exceptions are caught by the global exception handler in `App.java` and return **500**
