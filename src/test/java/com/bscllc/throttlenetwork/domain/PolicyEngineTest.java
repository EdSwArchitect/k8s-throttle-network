package com.bscllc.throttlenetwork.domain;

import com.bscllc.throttlenetwork.store.FileConfigStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PolicyEngineTest {

    private FileConfigStore configStore;
    private PolicyEngine engine;

    @BeforeEach
    void setUp(@TempDir Path tempDir) {
        ClusterCapacity capacity = new ClusterCapacity(1_073_741_824L, 1_073_741_824L); // 1 GB/s
        configStore = new FileConfigStore(tempDir.resolve("config.json"), capacity);
        engine = new PolicyEngine(configStore);
    }

    @Test
    void createPolicyStoresAndReturns() {
        Policy policy = new Policy("test",
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 1_000_000),
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 500_000),
                "desc");

        Policy result = engine.createPolicy(policy);

        assertNotNull(result.getId());
        assertEquals("test", result.getName());
        assertNotNull(configStore.getPolicy(result.getId()));
    }

    @Test
    void createPolicyResolvesPercentage() {
        Policy policy = new Policy("pct-test",
                new BandwidthLimit(BandwidthLimitType.PERCENTAGE, 2500), // 25%
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 500_000),
                null);

        engine.createPolicy(policy);

        // 25% of 1 GB/s = 268,435,456
        assertEquals(268_435_456L, policy.getIngressLimit().getResolved());
        assertEquals(268_435_456L, policy.getIngressLimit().effectiveRate());
    }

    @Test
    void updatePolicyReplacesExisting() {
        Policy original = new Policy("original",
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 100),
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 100),
                null);
        engine.createPolicy(original);

        Policy updated = new Policy("updated",
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 200),
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 200),
                "updated desc");

        Policy result = engine.updatePolicy(original.getId(), updated);

        assertEquals(original.getId(), result.getId());
        assertEquals("updated", result.getName());
    }

    @Test
    void updatePolicyThrowsForMissing() {
        Policy policy = new Policy("x",
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 100),
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 100),
                null);

        assertThrows(IllegalArgumentException.class, () -> engine.updatePolicy("nonexistent", policy));
    }

    @Test
    void deletePolicyRemovesIt() {
        Policy policy = new Policy("to-delete",
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 100),
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 100),
                null);
        engine.createPolicy(policy);

        engine.deletePolicy(policy.getId());

        assertNull(configStore.getPolicy(policy.getId()));
    }

    @Test
    void deletePolicyThrowsIfTargetsAssigned() {
        Policy policy = new Policy("in-use",
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 100),
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 100),
                null);
        engine.createPolicy(policy);

        KafkaTarget target = new KafkaTarget("my-client", ConnectionType.CLIENT_ID);
        configStore.saveTarget(target);
        engine.assignPolicy(target.getTargetId(), policy.getId());

        assertThrows(IllegalStateException.class, () -> engine.deletePolicy(policy.getId()));
    }

    @Test
    void assignPolicySetsEffectiveRates() {
        Policy policy = new Policy("assign-test",
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 5_000_000),
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 2_000_000),
                null);
        engine.createPolicy(policy);

        KafkaTarget target = new KafkaTarget("client-1", ConnectionType.CLIENT_ID);
        configStore.saveTarget(target);

        Target result = engine.assignPolicy(target.getTargetId(), policy.getId());

        assertEquals(5_000_000, result.getEffectiveIngressRate());
        assertEquals(2_000_000, result.getEffectiveEgressRate());
        assertEquals(policy.getId(), result.getPolicyId());
    }

    @Test
    void recalculatePercentagePoliciesUpdatesTargets() {
        Policy policy = new Policy("pct-policy",
                new BandwidthLimit(BandwidthLimitType.PERCENTAGE, 1000), // 10%
                new BandwidthLimit(BandwidthLimitType.PERCENTAGE, 500),  // 5%
                null);
        engine.createPolicy(policy);

        KafkaTarget target = new KafkaTarget("client-2", ConnectionType.CLIENT_ID);
        configStore.saveTarget(target);
        engine.assignPolicy(target.getTargetId(), policy.getId());

        // Change capacity to 2 GB/s
        configStore.setClusterCapacity(new ClusterCapacity(2_147_483_648L, 2_147_483_648L));

        List<Target> updated = engine.recalculatePercentagePolicies();

        assertEquals(1, updated.size());
        // 10% of 2 GB/s = 214,748,364
        assertEquals(214_748_364L, updated.get(0).getEffectiveIngressRate());
        // 5% of 2 GB/s = 107,374,182
        assertEquals(107_374_182L, updated.get(0).getEffectiveEgressRate());
    }

    @Test
    void resolvePercentageCalculation() {
        // 25% of 1 GB/s
        assertEquals(268_435_456L, PolicyEngine.resolvePercentage(2500, 1_073_741_824L));
        // 100% of 1 GB/s
        assertEquals(1_073_741_824L, PolicyEngine.resolvePercentage(10_000, 1_073_741_824L));
        // 0%
        assertEquals(0L, PolicyEngine.resolvePercentage(0, 1_073_741_824L));
        // 50% of 2 GB/s
        assertEquals(1_073_741_824L, PolicyEngine.resolvePercentage(5_000, 2_147_483_648L));
    }
}
