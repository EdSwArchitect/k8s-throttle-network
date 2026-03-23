package com.bscllc.throttlenetwork.kafka;

import com.bscllc.throttlenetwork.domain.KafkaTarget;
import com.bscllc.throttlenetwork.domain.Target;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;

public class KafkaQuotaApplicator {

    private static final Logger log = LoggerFactory.getLogger(KafkaQuotaApplicator.class);
    private static final int MAX_RETRIES = 3;

    private final KafkaAdminAdapter adminAdapter;

    public KafkaQuotaApplicator(KafkaAdminAdapter adminAdapter) {
        this.adminAdapter = adminAdapter;
    }

    public void apply(Target target) {
        if (!(target instanceof KafkaTarget kafkaTarget)) {
            throw new IllegalArgumentException("Expected KafkaTarget but got " + target.getClass().getSimpleName());
        }

        Exception lastException = null;
        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            try {
                adminAdapter.applyQuota(
                        kafkaTarget.getConnectionId(),
                        kafkaTarget.getConnectionType(),
                        kafkaTarget.getEffectiveIngressRate(),
                        kafkaTarget.getEffectiveEgressRate()
                );
                return;
            } catch (ExecutionException | InterruptedException | TimeoutException e) {
                lastException = e;
                log.warn("Attempt {}/{} failed to apply Kafka quota for target {}: {}",
                        attempt, MAX_RETRIES, target.getTargetId(), e.getMessage());
                if (attempt < MAX_RETRIES) {
                    try {
                        Thread.sleep((long) Math.pow(2, attempt) * 1000);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException("Interrupted while retrying Kafka quota application", ie);
                    }
                }
            }
        }
        throw new RuntimeException("Failed to apply Kafka quota after " + MAX_RETRIES + " attempts", lastException);
    }

    public void remove(Target target) {
        if (!(target instanceof KafkaTarget kafkaTarget)) {
            throw new IllegalArgumentException("Expected KafkaTarget but got " + target.getClass().getSimpleName());
        }

        try {
            adminAdapter.removeQuota(kafkaTarget.getConnectionId(), kafkaTarget.getConnectionType());
        } catch (ExecutionException | InterruptedException | TimeoutException e) {
            throw new RuntimeException("Failed to remove Kafka quota for target " + target.getTargetId(), e);
        }
    }
}
