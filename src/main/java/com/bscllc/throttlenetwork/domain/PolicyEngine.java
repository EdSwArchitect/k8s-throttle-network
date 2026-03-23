package com.bscllc.throttlenetwork.domain;

import com.bscllc.throttlenetwork.store.ConfigStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public class PolicyEngine {

    private static final Logger log = LoggerFactory.getLogger(PolicyEngine.class);

    private final ConfigStore configStore;

    public PolicyEngine(ConfigStore configStore) {
        this.configStore = configStore;
    }

    public Policy createPolicy(Policy policy) {
        policy.validate();
        resolvePercentageLimits(policy);
        configStore.savePolicy(policy);
        log.info("Created policy: {} ({})", policy.getName(), policy.getId());
        return policy;
    }

    public Policy updatePolicy(String policyId, Policy updated) {
        Policy existing = configStore.getPolicy(policyId);
        if (existing == null) {
            throw new IllegalArgumentException("Policy not found: " + policyId);
        }
        updated.setId(policyId);
        updated.validate();
        resolvePercentageLimits(updated);
        configStore.savePolicy(updated);
        log.info("Updated policy: {} ({})", updated.getName(), policyId);
        return updated;
    }

    public void deletePolicy(String policyId) {
        Policy existing = configStore.getPolicy(policyId);
        if (existing == null) {
            throw new IllegalArgumentException("Policy not found: " + policyId);
        }
        List<Target> assigned = configStore.getTargetsByPolicy(policyId);
        if (!assigned.isEmpty()) {
            throw new IllegalStateException(
                    "Cannot delete policy " + policyId + ": still assigned to " + assigned.size() + " target(s)");
        }
        configStore.deletePolicy(policyId);
        log.info("Deleted policy: {}", policyId);
    }

    public Target assignPolicy(String targetId, String policyId) {
        Target target = configStore.getTarget(targetId);
        if (target == null) {
            throw new IllegalArgumentException("Target not found: " + targetId);
        }
        Policy policy = configStore.getPolicy(policyId);
        if (policy == null) {
            throw new IllegalArgumentException("Policy not found: " + policyId);
        }

        resolvePercentageLimits(policy);
        target.setPolicyId(policyId);
        target.setEffectiveIngressRate(policy.getIngressLimit().effectiveRate());
        target.setEffectiveEgressRate(policy.getEgressLimit().effectiveRate());

        configStore.saveTarget(target);
        log.info("Assigned policy {} to target {}", policyId, targetId);
        return target;
    }

    public List<Target> recalculatePercentagePolicies() {
        ClusterCapacity capacity = configStore.getClusterCapacity();
        List<Policy> policies = configStore.getAllPolicies();
        List<Target> updatedTargets = new java.util.ArrayList<>();

        for (Policy policy : policies) {
            boolean changed = false;
            if (policy.getIngressLimit().getType() == BandwidthLimitType.PERCENTAGE) {
                long resolved = resolvePercentage(policy.getIngressLimit().getValue(),
                        capacity.getTotalIngressBytesPerSec());
                policy.getIngressLimit().setResolved(resolved);
                changed = true;
            }
            if (policy.getEgressLimit().getType() == BandwidthLimitType.PERCENTAGE) {
                long resolved = resolvePercentage(policy.getEgressLimit().getValue(),
                        capacity.getTotalEgressBytesPerSec());
                policy.getEgressLimit().setResolved(resolved);
                changed = true;
            }

            if (changed) {
                configStore.savePolicy(policy);
                List<Target> targets = configStore.getTargetsByPolicy(policy.getId());
                for (Target target : targets) {
                    target.setEffectiveIngressRate(policy.getIngressLimit().effectiveRate());
                    target.setEffectiveEgressRate(policy.getEgressLimit().effectiveRate());
                    configStore.saveTarget(target);
                    updatedTargets.add(target);
                }
            }
        }

        log.info("Recalculated percentage policies, updated {} target(s)", updatedTargets.size());
        return updatedTargets;
    }

    public void resolvePercentageLimits(Policy policy) {
        ClusterCapacity capacity = configStore.getClusterCapacity();

        if (policy.getIngressLimit().getType() == BandwidthLimitType.PERCENTAGE) {
            long resolved = resolvePercentage(policy.getIngressLimit().getValue(),
                    capacity.getTotalIngressBytesPerSec());
            policy.getIngressLimit().setResolved(resolved);
        }

        if (policy.getEgressLimit().getType() == BandwidthLimitType.PERCENTAGE) {
            long resolved = resolvePercentage(policy.getEgressLimit().getValue(),
                    capacity.getTotalEgressBytesPerSec());
            policy.getEgressLimit().setResolved(resolved);
        }
    }

    static long resolvePercentage(long basisPoints, long totalCapacity) {
        return (totalCapacity * basisPoints) / 10_000;
    }
}
