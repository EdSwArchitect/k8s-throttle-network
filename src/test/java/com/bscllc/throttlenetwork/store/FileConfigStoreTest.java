package com.bscllc.throttlenetwork.store;

import com.bscllc.throttlenetwork.domain.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FileConfigStoreTest {

    private FileConfigStore store;
    private Path configPath;

    @BeforeEach
    void setUp(@TempDir Path tempDir) {
        configPath = tempDir.resolve("test-config.json");
        store = new FileConfigStore(configPath, new ClusterCapacity(1_000_000_000L, 1_000_000_000L));
    }

    @Test
    void savesAndRetrievesPolicy() {
        Policy policy = new Policy("p1",
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 100),
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 200),
                "desc");

        store.savePolicy(policy);

        Policy retrieved = store.getPolicy(policy.getId());
        assertNotNull(retrieved);
        assertEquals("p1", retrieved.getName());
    }

    @Test
    void deletesPolicy() {
        Policy policy = new Policy("to-delete",
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 100),
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 100),
                null);
        store.savePolicy(policy);

        store.deletePolicy(policy.getId());

        assertNull(store.getPolicy(policy.getId()));
    }

    @Test
    void savesAndRetrievesKafkaTarget() {
        KafkaTarget target = new KafkaTarget("client-1", ConnectionType.CLIENT_ID);
        store.saveTarget(target);

        Target retrieved = store.getTarget(target.getTargetId());
        assertNotNull(retrieved);
        assertInstanceOf(KafkaTarget.class, retrieved);
        assertEquals("client-1", ((KafkaTarget) retrieved).getConnectionId());
    }

    @Test
    void savesAndRetrievesK8sTarget() {
        K8sWorkloadTarget target = new K8sWorkloadTarget("default", "my-app",
                WorkloadKind.DEPLOYMENT, RestartStrategy.ROLLING);
        store.saveTarget(target);

        Target retrieved = store.getTarget(target.getTargetId());
        assertNotNull(retrieved);
        assertInstanceOf(K8sWorkloadTarget.class, retrieved);
        assertEquals("my-app", ((K8sWorkloadTarget) retrieved).getName());
    }

    @Test
    void filtersTargetsByType() {
        store.saveTarget(new KafkaTarget("c1", ConnectionType.CLIENT_ID));
        store.saveTarget(new KafkaTarget("c2", ConnectionType.USER));
        store.saveTarget(new K8sWorkloadTarget("ns", "app", WorkloadKind.DEPLOYMENT, RestartStrategy.ROLLING));

        List<Target> kafkaTargets = store.getTargetsByType(TargetType.KAFKA);
        List<Target> k8sTargets = store.getTargetsByType(TargetType.K8S_WORKLOAD);

        assertEquals(2, kafkaTargets.size());
        assertEquals(1, k8sTargets.size());
    }

    @Test
    void filtersTargetsByPolicy() {
        KafkaTarget t1 = new KafkaTarget("c1", ConnectionType.CLIENT_ID);
        t1.setPolicyId("policy-a");
        KafkaTarget t2 = new KafkaTarget("c2", ConnectionType.CLIENT_ID);
        t2.setPolicyId("policy-b");
        KafkaTarget t3 = new KafkaTarget("c3", ConnectionType.CLIENT_ID);
        t3.setPolicyId("policy-a");

        store.saveTarget(t1);
        store.saveTarget(t2);
        store.saveTarget(t3);

        List<Target> policyA = store.getTargetsByPolicy("policy-a");
        assertEquals(2, policyA.size());
    }

    @Test
    void updatesClusterCapacity() {
        ClusterCapacity newCapacity = new ClusterCapacity(2_000_000_000L, 3_000_000_000L);
        store.setClusterCapacity(newCapacity);

        ClusterCapacity retrieved = store.getClusterCapacity();
        assertEquals(2_000_000_000L, retrieved.getTotalIngressBytesPerSec());
        assertEquals(3_000_000_000L, retrieved.getTotalEgressBytesPerSec());
    }

    @Test
    void persistAndLoadRoundTrip() {
        Policy policy = new Policy("persist-test",
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 500),
                new BandwidthLimit(BandwidthLimitType.PERCENTAGE, 2500),
                "roundtrip");
        store.savePolicy(policy);

        KafkaTarget kafkaTarget = new KafkaTarget("rt-client", ConnectionType.CLIENT_ID);
        kafkaTarget.setPolicyId(policy.getId());
        store.saveTarget(kafkaTarget);

        // Create a new store from the same file
        FileConfigStore store2 = new FileConfigStore(configPath,
                new ClusterCapacity(1_000_000_000L, 1_000_000_000L));
        store2.load();

        assertNotNull(store2.getPolicy(policy.getId()));
        assertEquals("persist-test", store2.getPolicy(policy.getId()).getName());
        assertNotNull(store2.getTarget(kafkaTarget.getTargetId()));
    }
}
