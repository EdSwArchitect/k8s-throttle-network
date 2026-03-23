package com.bscllc.throttlenetwork.domain;

import com.bscllc.throttlenetwork.api.dto.TargetRequest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TargetRequestTest {

    @Test
    void createsKafkaTarget() {
        TargetRequest request = new TargetRequest(
                TargetType.KAFKA, "my-client", ConnectionType.CLIENT_ID,
                null, null, null, null);

        Target target = request.toTarget();

        assertInstanceOf(KafkaTarget.class, target);
        assertEquals("my-client", ((KafkaTarget) target).getConnectionId());
    }

    @Test
    void createsK8sTarget() {
        TargetRequest request = new TargetRequest(
                TargetType.K8S_WORKLOAD, null, null,
                "default", "my-app", WorkloadKind.DEPLOYMENT, RestartStrategy.ROLLING);

        Target target = request.toTarget();

        assertInstanceOf(K8sWorkloadTarget.class, target);
        K8sWorkloadTarget wt = (K8sWorkloadTarget) target;
        assertEquals("default", wt.getNamespace());
        assertEquals("my-app", wt.getName());
        assertEquals(WorkloadKind.DEPLOYMENT, wt.getKind());
    }

    @Test
    void k8sTargetDefaultsToRollingRestart() {
        TargetRequest request = new TargetRequest(
                TargetType.K8S_WORKLOAD, null, null,
                "ns", "app", WorkloadKind.STATEFULSET, null);

        Target target = request.toTarget();

        assertEquals(RestartStrategy.ROLLING, ((K8sWorkloadTarget) target).getRestartStrategy());
    }

    @Test
    void kafkaTargetRejectsNullConnectionId() {
        TargetRequest request = new TargetRequest(
                TargetType.KAFKA, null, ConnectionType.CLIENT_ID,
                null, null, null, null);

        assertThrows(IllegalArgumentException.class, request::toTarget);
    }

    @Test
    void k8sTargetRejectsNullNamespace() {
        TargetRequest request = new TargetRequest(
                TargetType.K8S_WORKLOAD, null, null,
                null, "app", WorkloadKind.DEPLOYMENT, null);

        assertThrows(IllegalArgumentException.class, request::toTarget);
    }
}
