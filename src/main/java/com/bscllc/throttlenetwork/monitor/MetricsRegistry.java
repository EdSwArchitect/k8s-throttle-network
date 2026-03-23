package com.bscllc.throttlenetwork.monitor;

import com.bscllc.throttlenetwork.domain.*;
import com.bscllc.throttlenetwork.store.ConfigStore;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.Tag;

import java.util.List;

public class MetricsRegistry {

    private final MeterRegistry registry;
    private final ConfigStore configStore;

    // API metrics
    private static final String API_REQUESTS = "throttle_network_api_requests";
    private static final String API_DURATION = "throttle_network_api_request_duration_seconds";
    private static final String APPLY_ERRORS = "throttle_network_apply_errors";

    public MetricsRegistry(MeterRegistry registry, ConfigStore configStore) {
        this.registry = registry;
        this.configStore = configStore;
        registerGauges();
    }

    private void registerGauges() {
        // Policy count
        Gauge.builder("throttle_network_policies_total", configStore,
                        store -> store.getAllPolicies().size())
                .description("Total number of bandwidth policies")
                .register(registry);

        // Target counts
        Gauge.builder("throttle_network_targets_total", configStore,
                        store -> store.getAllTargets().size())
                .tag("target_type", "all")
                .description("Total number of managed targets")
                .register(registry);

        Gauge.builder("throttle_network_targets_total", configStore,
                        store -> store.getTargetsByType(TargetType.KAFKA).size())
                .tag("target_type", "KAFKA")
                .description("Number of Kafka targets")
                .register(registry);

        Gauge.builder("throttle_network_targets_total", configStore,
                        store -> store.getTargetsByType(TargetType.K8S_WORKLOAD).size())
                .tag("target_type", "K8S_WORKLOAD")
                .description("Number of K8S workload targets")
                .register(registry);

        // Cluster capacity
        Gauge.builder("throttle_network_cluster_ingress_capacity_bytes_per_sec", configStore,
                        store -> store.getClusterCapacity().getTotalIngressBytesPerSec())
                .description("Declared cluster ingress capacity in bytes/sec")
                .register(registry);

        Gauge.builder("throttle_network_cluster_egress_capacity_bytes_per_sec", configStore,
                        store -> store.getClusterCapacity().getTotalEgressBytesPerSec())
                .description("Declared cluster egress capacity in bytes/sec")
                .register(registry);
    }

    public void registerTargetMetrics(Target target) {
        List<Tag> tags = List.of(
                Tag.of("target_id", target.getTargetId()),
                Tag.of("target_type", target.getTargetType().name())
        );

        Gauge.builder("throttle_network_bandwidth_ingress_limit_bytes_per_sec",
                        target, Target::getEffectiveIngressRate)
                .tags(tags)
                .description("Configured ingress bandwidth limit in bytes/sec")
                .register(registry);

        Gauge.builder("throttle_network_bandwidth_egress_limit_bytes_per_sec",
                        target, Target::getEffectiveEgressRate)
                .tags(tags)
                .description("Configured egress bandwidth limit in bytes/sec")
                .register(registry);
    }

    public void registerBandwidthUsage(BandwidthUsage usage) {
        List<Tag> tags = List.of(
                Tag.of("target_id", usage.getTargetId()),
                Tag.of("target_type", usage.getTargetType().name())
        );

        Gauge.builder("throttle_network_bandwidth_ingress_current_bytes_per_sec",
                        usage, BandwidthUsage::getCurrentIngressBytesPerSec)
                .tags(tags)
                .description("Current ingress bandwidth usage in bytes/sec")
                .register(registry);

        Gauge.builder("throttle_network_bandwidth_egress_current_bytes_per_sec",
                        usage, BandwidthUsage::getCurrentEgressBytesPerSec)
                .tags(tags)
                .description("Current egress bandwidth usage in bytes/sec")
                .register(registry);

        Gauge.builder("throttle_network_bandwidth_ingress_usage_ratio",
                        usage, u -> u.getLimitIngressBytesPerSec() > 0
                                ? (double) u.getCurrentIngressBytesPerSec() / u.getLimitIngressBytesPerSec()
                                : 0)
                .tags(tags)
                .description("Ingress bandwidth usage ratio (current / limit)")
                .register(registry);

        Gauge.builder("throttle_network_bandwidth_egress_usage_ratio",
                        usage, u -> u.getLimitEgressBytesPerSec() > 0
                                ? (double) u.getCurrentEgressBytesPerSec() / u.getLimitEgressBytesPerSec()
                                : 0)
                .tags(tags)
                .description("Egress bandwidth usage ratio (current / limit)")
                .register(registry);
    }

    public Counter apiRequestCounter(String method, String path, int status) {
        return Counter.builder(API_REQUESTS)
                .tag("method", method)
                .tag("path", path)
                .tag("status", String.valueOf(status))
                .description("Total API requests")
                .register(registry);
    }

    public Timer apiRequestTimer(String method, String path) {
        return Timer.builder(API_DURATION)
                .tag("method", method)
                .tag("path", path)
                .description("API request duration")
                .register(registry);
    }

    public Counter applyErrorCounter(String targetType) {
        return Counter.builder(APPLY_ERRORS)
                .tag("target_type", targetType)
                .description("Total throttle apply errors")
                .register(registry);
    }

    public MeterRegistry getRegistry() {
        return registry;
    }
}
