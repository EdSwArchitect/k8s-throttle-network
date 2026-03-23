package com.bscllc.throttlenetwork.api.dto;

import com.bscllc.throttlenetwork.domain.*;

public record TargetResponse(
        String targetId,
        TargetType targetType,
        String policyId,
        long effectiveIngressRate,
        long effectiveEgressRate,
        // Kafka-specific
        String connectionId,
        ConnectionType connectionType,
        // K8S-specific
        String namespace,
        String name,
        WorkloadKind kind,
        RestartStrategy restartStrategy
) {
    public static TargetResponse from(Target target) {
        return switch (target) {
            case KafkaTarget kt -> new TargetResponse(
                    kt.getTargetId(), kt.getTargetType(), kt.getPolicyId(),
                    kt.getEffectiveIngressRate(), kt.getEffectiveEgressRate(),
                    kt.getConnectionId(), kt.getConnectionType(),
                    null, null, null, null
            );
            case K8sWorkloadTarget wt -> new TargetResponse(
                    wt.getTargetId(), wt.getTargetType(), wt.getPolicyId(),
                    wt.getEffectiveIngressRate(), wt.getEffectiveEgressRate(),
                    null, null,
                    wt.getNamespace(), wt.getName(), wt.getKind(), wt.getRestartStrategy()
            );
        };
    }
}
