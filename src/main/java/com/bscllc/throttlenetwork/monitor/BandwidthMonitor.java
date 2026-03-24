package com.bscllc.throttlenetwork.monitor;

import com.bscllc.throttlenetwork.domain.BandwidthUsage;
import com.bscllc.throttlenetwork.domain.Target;
import com.bscllc.throttlenetwork.domain.TargetType;
import com.bscllc.throttlenetwork.store.ConfigStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

public class BandwidthMonitor implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(BandwidthMonitor.class);

    private final ConfigStore configStore;
    private final MetricsRegistry metricsRegistry;
    private final int pollingIntervalSeconds;
    private final ScheduledExecutorService scheduler;
    private final Map<String, BandwidthUsage> latestUsage = new ConcurrentHashMap<>();

    public BandwidthMonitor(ConfigStore configStore, int pollingIntervalSeconds) {
        this(configStore, pollingIntervalSeconds, null);
    }

    public BandwidthMonitor(ConfigStore configStore, int pollingIntervalSeconds,
                            MetricsRegistry metricsRegistry) {
        this.configStore = configStore;
        this.pollingIntervalSeconds = pollingIntervalSeconds;
        this.metricsRegistry = metricsRegistry;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "bandwidth-monitor");
            t.setDaemon(true);
            return t;
        });
    }

    public void start() {
        scheduler.scheduleAtFixedRate(this::poll, 0, pollingIntervalSeconds, TimeUnit.SECONDS);
        log.info("Bandwidth monitor started with {}s polling interval", pollingIntervalSeconds);
    }

    private void poll() {
        try {
            List<Target> targets = configStore.getAllTargets();
            for (Target target : targets) {
                if (target.getPolicyId() == null) {
                    continue;
                }
                // Placeholder: actual metric collection would query Kafka JMX / K8S metrics-server
                BandwidthUsage usage = new BandwidthUsage(
                        target.getTargetId(),
                        target.getTargetType(),
                        0, // actual ingress - to be implemented with real metric sources
                        0, // actual egress - to be implemented with real metric sources
                        target.getEffectiveIngressRate(),
                        target.getEffectiveEgressRate()
                );
                latestUsage.put(target.getTargetId(), usage);
                if (metricsRegistry != null) {
                    metricsRegistry.registerBandwidthUsage(usage);
                    metricsRegistry.registerTargetMetrics(target);
                }
            }
            log.debug("Polled bandwidth for {} targets", targets.size());
        } catch (Exception e) {
            log.error("Error polling bandwidth metrics", e);
        }
    }

    public List<BandwidthUsage> getAllUsage() {
        return List.copyOf(latestUsage.values());
    }

    public List<BandwidthUsage> getUsageByType(TargetType type) {
        return latestUsage.values().stream()
                .filter(u -> u.getTargetType() == type)
                .toList();
    }

    public BandwidthUsage getUsage(String targetId) {
        return latestUsage.get(targetId);
    }

    @Override
    public void close() {
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
        log.info("Bandwidth monitor stopped");
    }
}
