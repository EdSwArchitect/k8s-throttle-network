# dispatch

Routing layer that decouples the policy engine from the target-specific enforcement mechanisms.

## ThrottleDispatcher

Routes resolved policy changes to the correct applicator based on the target's type.

### How it works

1. Receives a `Target` with resolved effective rates from the `PolicyEngine`
2. Inspects `target.getTargetType()`
3. Delegates to:
   - `KafkaQuotaApplicator` for `KAFKA` targets
   - `K8sWorkloadApplicator` for `K8S_WORKLOAD` targets

### Methods

| Method | Description |
|--------|-------------|
| `apply(target)` | Applies the throttle for a single target |
| `remove(target)` | Removes the throttle for a single target |
| `applyAll(targets)` | Applies throttles for a list of targets, collecting successes and failures independently |

### DispatchResult

The `applyAll` method returns a `DispatchResult` record:
- `successes` -- list of target IDs that were applied successfully
- `failures` -- list of maps with `targetId` and `error` for each failure
- `hasFailures()` -- convenience check

Kafka and K8S targets are applied independently. A failure on one target does not prevent other targets from being applied. This is important during capacity recalculations where a mixed set of Kafka and K8S targets may need updating.

## Testing

`ThrottleDispatcherTest` covers:
- Kafka targets are dispatched to the Kafka applicator
- K8S targets are dispatched to the K8S applicator
- `applyAll` correctly collects successes and failures when some targets fail
