# config

Application configuration loading from YAML files with environment variable overrides.

## AppConfig

Loads configuration from a YAML file using SnakeYAML. Provides typed getters for all configuration properties.

### Loading order

1. If a file path is passed as the first command-line argument, load from that path
2. Otherwise, load `application.yaml` from the classpath (`src/main/resources/`)
3. If classpath loading fails, use built-in defaults
4. Environment variables override YAML values for `METRICS_ENABLED` and `METRICS_PORT`

### Configuration sections

| Section | Properties | Defaults |
|---------|-----------|----------|
| `server` | `port` | `8080` |
| `kafka` | `bootstrap-servers`, `security-protocol`, `sasl-mechanism`, `sasl-jaas-config` | `localhost:9092`, `PLAINTEXT` |
| `kubernetes` | `kubeconfig-path`, `managed-namespaces` | auto-detect, all namespaces |
| `cluster` | `total-ingress-bandwidth-bytes-per-sec`, `total-egress-bandwidth-bytes-per-sec` | 1 GB/s each |
| `monitor` | `polling-interval-seconds` | `30` |
| `store` | `persistence-path` | `config.json` |
| `metrics` | `enabled`, `port` | `true`, `9090` |

### Methods

| Method | Description |
|--------|-------------|
| `load(Path)` | Load from a file path |
| `loadFromClasspath(String)` | Load from classpath resource |
| `toKafkaProperties()` | Converts Kafka config into a `java.util.Properties` for the Kafka AdminClient |
| Getters | One getter per property (e.g., `getServerPort()`, `isMetricsEnabled()`) |

### Environment variable overrides

For container deployments where YAML files are mounted as ConfigMaps, two properties can be overridden via environment variables:
- `METRICS_ENABLED` -- set to `"true"` or `"false"`
- `METRICS_PORT` -- set to a port number string

These are applied after YAML parsing, so they take precedence.
