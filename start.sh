#!/usr/bin/env bash
set -euo pipefail

CLUSTER_NAME="throttle-network"

echo "==> Checking prerequisites..."
for cmd in kind kubectl helm skaffold; do
  if ! command -v "$cmd" &>/dev/null; then
    echo "ERROR: $cmd is not installed" >&2
    exit 1
  fi
done

# Create Kind cluster if it doesn't exist
if kind get clusters 2>/dev/null | grep -q "^${CLUSTER_NAME}$"; then
  echo "==> Kind cluster '${CLUSTER_NAME}' already exists, skipping creation"
else
  echo "==> Creating Kind cluster '${CLUSTER_NAME}'..."
  kind create cluster --config kind-cluster.yaml
fi

# Install Strimzi operator
if helm list -q | grep -q "^strimzi$"; then
  echo "==> Strimzi operator already installed, skipping"
else
  echo "==> Installing Strimzi Kafka operator..."
  helm repo add strimzi https://strimzi.io/charts/ 2>/dev/null || true
  helm repo update strimzi
  helm install strimzi strimzi/strimzi-kafka-operator --wait
fi

# Deploy Kafka cluster
if kubectl get kafka my-cluster &>/dev/null; then
  echo "==> Kafka cluster 'my-cluster' already exists, skipping"
else
  echo "==> Deploying Kafka cluster (KRaft, single node)..."
  kubectl apply -f k8s/kafka-cluster.yaml
  echo "==> Waiting for Kafka cluster to be ready (up to 5 min)..."
  kubectl wait kafka/my-cluster --for=condition=Ready --timeout=300s
fi

# Install Prometheus + Grafana (kube-prometheus-stack)
if helm list -q | grep -q "^prometheus$"; then
  echo "==> Prometheus stack already installed, skipping"
else
  echo "==> Installing Prometheus + Grafana..."
  helm repo add prometheus-community https://prometheus-community.github.io/helm-charts 2>/dev/null || true
  helm repo update prometheus-community
  helm install prometheus prometheus-community/kube-prometheus-stack \
    --set alertmanager.enabled=false \
    --set nodeExporter.enabled=false \
    --set kubeStateMetrics.enabled=false \
    --set grafana.adminPassword=admin \
    --set grafana.sidecar.dashboards.enabled=true \
    --set grafana.sidecar.dashboards.label=grafana_dashboard \
    --set 'prometheus.prometheusSpec.additionalScrapeConfigs[0].job_name=throttle-network' \
    --set 'prometheus.prometheusSpec.additionalScrapeConfigs[0].kubernetes_sd_configs[0].role=endpoints' \
    --set 'prometheus.prometheusSpec.additionalScrapeConfigs[0].relabel_configs[0].source_labels[0]=__meta_kubernetes_service_name' \
    --set 'prometheus.prometheusSpec.additionalScrapeConfigs[0].relabel_configs[0].regex=throttle-network' \
    --set 'prometheus.prometheusSpec.additionalScrapeConfigs[0].relabel_configs[0].action=keep' \
    --set 'prometheus.prometheusSpec.additionalScrapeConfigs[0].relabel_configs[1].source_labels[0]=__meta_kubernetes_endpoint_port_name' \
    --set 'prometheus.prometheusSpec.additionalScrapeConfigs[0].relabel_configs[1].regex=metrics' \
    --set 'prometheus.prometheusSpec.additionalScrapeConfigs[0].relabel_configs[1].action=keep' \
    --wait
fi

# Deploy the app
echo "==> Building and deploying throttle-network..."
skaffold run

echo ""
echo "==> Done! throttle-network is running in Kind cluster '${CLUSTER_NAME}'."
echo "    API:      http://localhost:8080/api/v1/health"
echo "    Metrics:  http://localhost:9090/metrics"
echo "    Grafana:  http://localhost:3000 (admin/admin)"
echo "    Run 'skaffold dev' for live-reload development."
echo "    Run './stop.sh' to tear everything down."
