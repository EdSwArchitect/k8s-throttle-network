package com.bscllc.throttlenetwork.dispatch;

import com.bscllc.throttlenetwork.domain.Target;
import com.bscllc.throttlenetwork.domain.TargetType;
import com.bscllc.throttlenetwork.k8s.K8sWorkloadApplicator;
import com.bscllc.throttlenetwork.kafka.KafkaQuotaApplicator;
import com.bscllc.throttlenetwork.monitor.MetricsRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ThrottleDispatcher {

    private static final Logger log = LoggerFactory.getLogger(ThrottleDispatcher.class);

    private final KafkaQuotaApplicator kafkaApplicator;
    private final K8sWorkloadApplicator k8sApplicator;
    private final MetricsRegistry metricsRegistry;

    public ThrottleDispatcher(KafkaQuotaApplicator kafkaApplicator, K8sWorkloadApplicator k8sApplicator) {
        this(kafkaApplicator, k8sApplicator, null);
    }

    public ThrottleDispatcher(KafkaQuotaApplicator kafkaApplicator, K8sWorkloadApplicator k8sApplicator,
                              MetricsRegistry metricsRegistry) {
        this.kafkaApplicator = kafkaApplicator;
        this.k8sApplicator = k8sApplicator;
        this.metricsRegistry = metricsRegistry;
    }

    public DispatchResult applyAll(List<Target> targets) {
        List<String> successes = new ArrayList<>();
        List<Map<String, String>> failures = new ArrayList<>();

        for (Target target : targets) {
            try {
                apply(target);
                successes.add(target.getTargetId());
            } catch (Exception e) {
                log.error("Failed to apply throttle for target {}: {}", target.getTargetId(), e.getMessage(), e);
                if (metricsRegistry != null) {
                    metricsRegistry.applyErrorCounter(target.getTargetType().name()).increment();
                }
                failures.add(Map.of(
                        "targetId", target.getTargetId(),
                        "error", e.getMessage()
                ));
            }
        }

        return new DispatchResult(successes, failures);
    }

    public void apply(Target target) {
        if (target.getTargetType() == TargetType.KAFKA) {
            kafkaApplicator.apply(target);
        } else if (target.getTargetType() == TargetType.K8S_WORKLOAD) {
            k8sApplicator.apply(target);
        } else {
            throw new IllegalArgumentException("Unknown target type: " + target.getTargetType());
        }
    }

    public void remove(Target target) {
        if (target.getTargetType() == TargetType.KAFKA) {
            kafkaApplicator.remove(target);
        } else if (target.getTargetType() == TargetType.K8S_WORKLOAD) {
            k8sApplicator.remove(target);
        } else {
            throw new IllegalArgumentException("Unknown target type: " + target.getTargetType());
        }
    }

    public record DispatchResult(List<String> successes, List<Map<String, String>> failures) {
        public boolean hasFailures() {
            return !failures.isEmpty();
        }
    }
}
