# monitor

Bandwidth usage monitoring and Prometheus metrics exposition.

## BandwidthMonitor

Periodically polls for bandwidth usage data across all managed targets.

### Behavior

- Runs on a single daemon thread with a configurable polling interval (default: 30 seconds)
- On each poll, iterates all targets that have an assigned policy
- Stores the latest `BandwidthUsage` snapshot per target in a `ConcurrentHashMap`
- Current implementation creates placeholder usage records (actual ingress/egress set to 0). Real metric collection from Kafka JMX and K8S metrics-server is to be implemented.

### Methods

| Method | Description |
|--------|-------------|
| `start()` | Begins the polling loop |
| `getAllUsage()` | Returns usage for all targets |
| `getUsageByType(type)` | Returns usage filtered by `KAFKA` or `K8S_WORKLOAD` |
| `getUsage(targetId)` | Returns usage for a specific target |
| `close()` | Stops the polling loop (5-second graceful shutdown) |

## MetricsServer

Lightweight HTTP server that exposes Prometheus metrics on a dedicated port (default: 9090).

- Uses the JDK built-in `com.sun.net.httpserver.HttpServer` -- no additional dependencies
- Serves the Prometheus scrape format at `/metrics`
- Backed by a `PrometheusMeterRegistry` from Micrometer

### Methods

| Method | Description |
|--------|-------------|
| `start()` | Starts the HTTP server |
| `getRegistry()` | Returns the `PrometheusMeterRegistry` for registering metrics |
| `close()` | Stops the server and closes the registry |

## MetricsRegistry

Registers all application metrics with a Micrometer `MeterRegistry`.

### Gauges (registered at startup)

| Metric | Labels | Description |
|--------|--------|-------------|
| `throttle_network_policies_total` | -- | Number of policies |
| `throttle_network_targets_total` | `target_type` | Number of targets (all, KAFKA, K8S_WORKLOAD) |
| `throttle_network_cluster_ingress_capacity_bytes_per_sec` | -- | Declared cluster ingress capacity |
| `throttle_network_cluster_egress_capacity_bytes_per_sec` | -- | Declared cluster egress capacity |

### Per-target gauges (registered dynamically)

| Metric | Labels | Description |
|--------|--------|-------------|
| `throttle_network_bandwidth_ingress_limit_bytes_per_sec` | `target_id`, `target_type` | Configured ingress limit |
| `throttle_network_bandwidth_egress_limit_bytes_per_sec` | `target_id`, `target_type` | Configured egress limit |
| `throttle_network_bandwidth_ingress_current_bytes_per_sec` | `target_id`, `target_type` | Current ingress usage |
| `throttle_network_bandwidth_egress_current_bytes_per_sec` | `target_id`, `target_type` | Current egress usage |
| `throttle_network_bandwidth_ingress_usage_ratio` | `target_id`, `target_type` | Ingress utilization (current / limit) |
| `throttle_network_bandwidth_egress_usage_ratio` | `target_id`, `target_type` | Egress utilization (current / limit) |

### API metrics (created on demand)

| Metric | Labels | Type | Description |
|--------|--------|------|-------------|
| `throttle_network_api_requests` | `method`, `path`, `status` | Counter | Total API requests |
| `throttle_network_api_request_duration_seconds` | `method`, `path` | Timer/Histogram | Request duration |
| `throttle_network_apply_errors` | `target_type` | Counter | Throttle application failures |
