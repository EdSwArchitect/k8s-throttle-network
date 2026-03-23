package com.bscllc.throttlenetwork.dispatch;

import com.bscllc.throttlenetwork.domain.*;
import com.bscllc.throttlenetwork.k8s.K8sWorkloadApplicator;
import com.bscllc.throttlenetwork.kafka.KafkaQuotaApplicator;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ThrottleDispatcherTest {

    @Test
    void dispatchesKafkaTargetToKafkaApplicator() {
        AtomicInteger kafkaCalls = new AtomicInteger();
        AtomicInteger k8sCalls = new AtomicInteger();

        KafkaQuotaApplicator kafkaApplicator = new KafkaQuotaApplicator(null) {
            @Override
            public void apply(Target target) {
                kafkaCalls.incrementAndGet();
            }
        };
        K8sWorkloadApplicator k8sApplicator = new K8sWorkloadApplicator(null) {
            @Override
            public void apply(Target target) {
                k8sCalls.incrementAndGet();
            }
        };

        ThrottleDispatcher dispatcher = new ThrottleDispatcher(kafkaApplicator, k8sApplicator);

        KafkaTarget target = new KafkaTarget("client", ConnectionType.CLIENT_ID);
        dispatcher.apply(target);

        assertEquals(1, kafkaCalls.get());
        assertEquals(0, k8sCalls.get());
    }

    @Test
    void dispatchesK8sTargetToK8sApplicator() {
        AtomicInteger kafkaCalls = new AtomicInteger();
        AtomicInteger k8sCalls = new AtomicInteger();

        KafkaQuotaApplicator kafkaApplicator = new KafkaQuotaApplicator(null) {
            @Override
            public void apply(Target target) {
                kafkaCalls.incrementAndGet();
            }
        };
        K8sWorkloadApplicator k8sApplicator = new K8sWorkloadApplicator(null) {
            @Override
            public void apply(Target target) {
                k8sCalls.incrementAndGet();
            }
        };

        ThrottleDispatcher dispatcher = new ThrottleDispatcher(kafkaApplicator, k8sApplicator);

        K8sWorkloadTarget target = new K8sWorkloadTarget("ns", "app",
                WorkloadKind.DEPLOYMENT, RestartStrategy.ROLLING);
        dispatcher.apply(target);

        assertEquals(0, kafkaCalls.get());
        assertEquals(1, k8sCalls.get());
    }

    @Test
    void applyAllCollectsFailures() {
        KafkaQuotaApplicator kafkaApplicator = new KafkaQuotaApplicator(null) {
            @Override
            public void apply(Target target) {
                throw new RuntimeException("Kafka down");
            }
        };
        K8sWorkloadApplicator k8sApplicator = new K8sWorkloadApplicator(null) {
            @Override
            public void apply(Target target) {
                // succeeds
            }
        };

        ThrottleDispatcher dispatcher = new ThrottleDispatcher(kafkaApplicator, k8sApplicator);

        KafkaTarget kafkaTarget = new KafkaTarget("c1", ConnectionType.CLIENT_ID);
        K8sWorkloadTarget k8sTarget = new K8sWorkloadTarget("ns", "app",
                WorkloadKind.DEPLOYMENT, RestartStrategy.ROLLING);

        ThrottleDispatcher.DispatchResult result = dispatcher.applyAll(List.of(kafkaTarget, k8sTarget));

        assertTrue(result.hasFailures());
        assertEquals(1, result.successes().size());
        assertEquals(1, result.failures().size());
        assertEquals(k8sTarget.getTargetId(), result.successes().get(0));
    }
}
