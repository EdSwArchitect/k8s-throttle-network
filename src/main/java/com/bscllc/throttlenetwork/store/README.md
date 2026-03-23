# store

Configuration persistence layer. Stores policies, targets, and cluster capacity in memory with write-through persistence to disk.

## Interface: ConfigStore

Defines the contract for all configuration storage operations:

### Policy operations
- `savePolicy(policy)` -- create or update
- `getPolicy(policyId)` -- retrieve by ID, returns null if not found
- `getAllPolicies()` -- list all
- `deletePolicy(policyId)` -- remove

### Target operations
- `saveTarget(target)` -- create or update (handles both `KafkaTarget` and `K8sWorkloadTarget`)
- `getTarget(targetId)` -- retrieve by ID
- `getAllTargets()` -- list all targets of any type
- `getTargetsByType(type)` -- filter by `KAFKA` or `K8S_WORKLOAD`
- `getTargetsByPolicy(policyId)` -- find all targets assigned to a specific policy
- `deleteTarget(targetId)` -- remove

### Cluster capacity
- `getClusterCapacity()` -- current declared capacity
- `setClusterCapacity(capacity)` -- update (triggers persist)

### Persistence
- `persist()` -- write current state to disk
- `load()` -- read state from disk on startup

## Implementation: FileConfigStore

Uses `ConcurrentHashMap` for thread-safe in-memory reads and writes. Every mutation triggers a synchronous write-through to a JSON file.

### Serialization

Uses Jackson with `JavaTimeModule` for `Instant` support. The `Target` sealed interface uses `@JsonTypeInfo` annotations for polymorphic serialization -- each target is stored with a `@type` discriminator field (`"kafka"` or `"k8s_workload"`).

The persisted file format is a `StoreSnapshot` record containing:
- `policies` -- list of all policies
- `targets` -- list of all targets (mixed types)
- `clusterCapacity` -- current capacity declaration

### Startup behavior

On startup, `load()` reads the JSON file (if it exists) and populates the in-memory maps. If the file doesn't exist, the store starts empty with the default cluster capacity provided at construction time.

## Testing

`FileConfigStoreTest` covers:
- Policy and target CRUD
- Filtering by type and policy
- Cluster capacity updates
- Persist-and-load round-trip (verifies serialization/deserialization of polymorphic targets)
