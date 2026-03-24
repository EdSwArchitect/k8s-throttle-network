#!/usr/bin/env bash
set -euo pipefail

CLUSTER_NAME="throttle-network"

if kind get clusters 2>/dev/null | grep -q "^${CLUSTER_NAME}$"; then
  echo "==> Deleting Kind cluster '${CLUSTER_NAME}'..."
  kind delete cluster --name "${CLUSTER_NAME}"
  echo "==> Cluster deleted."
else
  echo "==> Kind cluster '${CLUSTER_NAME}' does not exist, nothing to do."
fi
