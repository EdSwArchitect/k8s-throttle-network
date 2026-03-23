# k8s

Kubernetes API integration for applying bandwidth limits to non-Kafka workloads via CNI bandwidth annotations.

## K8sClientAdapter

Low-level wrapper around the fabric8 `KubernetesClient`. This is the only class in the application that directly depends on `io.fabric8.kubernetes`.

### How bandwidth limiting works

Kubernetes supports pod-level bandwidth limiting through the CNI bandwidth plugin. Two annotations on the pod (or pod template) control the limits:
- `kubernetes.io/ingress-bandwidth` -- inbound traffic cap (e.g., `"50M"`)
- `kubernetes.io/egress-bandwidth` -- outbound traffic cap (e.g., `"10M"`)

For Deployments, StatefulSets, and DaemonSets, the annotations are placed on the **pod template**. Changing the pod template triggers a rolling restart automatically.

### Operations

| Method | Description |
|--------|-------------|
| `patchWorkloadAnnotations(namespace, name, kind, ingressBps, egressBps)` | Sets bandwidth annotations on the target workload |
| `removeWorkloadAnnotations(namespace, name, kind)` | Removes bandwidth annotations |
| `workloadExists(namespace, name, kind)` | Checks if the workload exists in the cluster |

### Bandwidth formatting

The `formatBandwidth` method converts bytes/sec to Kubernetes-compatible bandwidth strings:
- Values divisible by 1 GiB are formatted as `"1G"`, `"2G"`, etc.
- Values divisible by 1 MiB are formatted as `"50M"`, `"100M"`, etc.
- Values divisible by 1 KiB are formatted as `"512K"`, etc.
- Other values are passed as raw byte counts

### Supported resource kinds

- `DEPLOYMENT` -- patches `.spec.template.metadata.annotations`
- `STATEFULSET` -- patches `.spec.template.metadata.annotations`
- `DAEMONSET` -- patches `.spec.template.metadata.annotations`
- `POD` -- patches `.metadata.annotations` directly (takes effect only if the CNI plugin supports hot-reconfiguration)

### Prerequisites

- The cluster's CNI plugin must have the bandwidth plugin enabled
- The application's ServiceAccount needs RBAC permissions to `get`, `list`, and `patch` the target resources

## K8sWorkloadApplicator

Higher-level component that applies resolved bandwidth policies to K8S workload targets.

### Methods

| Method | Description |
|--------|-------------|
| `apply(target)` | Verifies the workload exists, then patches its bandwidth annotations |
| `remove(target)` | Removes bandwidth annotations from the workload |

Both methods validate that the target is a `K8sWorkloadTarget` instance. The `apply` method checks `workloadExists()` first and throws `IllegalStateException` if the workload is not found.
