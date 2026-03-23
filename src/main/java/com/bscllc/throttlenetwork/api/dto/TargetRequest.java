package com.bscllc.throttlenetwork.api.dto;

import com.bscllc.throttlenetwork.domain.*;

public record TargetRequest(
        TargetType targetType,
        // Kafka fields
        String connectionId,
        ConnectionType connectionType,
        // K8S fields
        String namespace,
        String name,
        WorkloadKind kind,
        RestartStrategy restartStrategy
) {
    public Target toTarget() {
        return switch (targetType) {
            case KAFKA -> {
                if (connectionId == null || connectionType == null) {
                    throw new IllegalArgumentException("connectionId and connectionType required for KAFKA targets");
                }
                yield new KafkaTarget(connectionId, connectionType);
            }
            case K8S_WORKLOAD -> {
                if (namespace == null || name == null || kind == null) {
                    throw new IllegalArgumentException("namespace, name, and kind required for K8S_WORKLOAD targets");
                }
                yield new K8sWorkloadTarget(namespace, name, kind,
                        restartStrategy != null ? restartStrategy : RestartStrategy.ROLLING);
            }
        };
    }
}
