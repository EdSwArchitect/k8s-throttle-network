# kafka

Kafka Admin Client integration for applying and removing client bandwidth quotas.

## KafkaAdminAdapter

Low-level wrapper around the Kafka `AdminClient` API. This is the only class in the application that directly depends on `org.apache.kafka.clients`.

### Operations

| Method | Description |
|--------|-------------|
| `applyQuota(connectionId, connectionType, ingressBytesPerSec, egressBytesPerSec)` | Sets `producer_byte_rate` and `consumer_byte_rate` quotas for a client-id or user |
| `removeQuota(connectionId, connectionType)` | Removes both quota entries |
| `describeQuotas(filter)` | Reads current quotas from the cluster |
| `describeAllQuotas()` | Reads all quotas (no filter) |

### Quota mapping

Kafka quotas use different terminology than this application:
- **Ingress** (data into Kafka = producer writes) maps to `producer_byte_rate`
- **Egress** (data out of Kafka = consumer fetches) maps to `consumer_byte_rate`

### Connection

Constructed with either a `Properties` object (for full Kafka client configuration including SASL/SSL) or a simple bootstrap servers string. The adapter implements `AutoCloseable` and should be closed on application shutdown.

### Timeout

All admin operations have a 30-second timeout.

## KafkaQuotaApplicator

Higher-level component that applies resolved bandwidth policies to Kafka targets. Adds retry logic on top of `KafkaAdminAdapter`.

### Retry behavior

- Retries up to 3 times on transient failures (`ExecutionException`, `InterruptedException`, `TimeoutException`)
- Uses exponential backoff: 2s, 4s, 8s
- Throws `RuntimeException` after all retries are exhausted

### Methods

| Method | Description |
|--------|-------------|
| `apply(target)` | Applies the target's effective ingress/egress rates as Kafka quotas |
| `remove(target)` | Removes the quota for the target |

Both methods validate that the target is a `KafkaTarget` instance.
