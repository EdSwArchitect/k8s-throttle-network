package com.bscllc.throttlenetwork;

import com.bscllc.throttlenetwork.api.MetricsMiddleware;
import com.bscllc.throttlenetwork.api.controller.*;
import com.bscllc.throttlenetwork.api.dto.ErrorResponse;
import com.bscllc.throttlenetwork.config.AppConfig;
import com.bscllc.throttlenetwork.dispatch.ThrottleDispatcher;
import com.bscllc.throttlenetwork.domain.ClusterCapacity;
import com.bscllc.throttlenetwork.domain.PolicyEngine;
import com.bscllc.throttlenetwork.k8s.K8sClientAdapter;
import com.bscllc.throttlenetwork.k8s.K8sWorkloadApplicator;
import com.bscllc.throttlenetwork.kafka.KafkaAdminAdapter;
import com.bscllc.throttlenetwork.kafka.KafkaQuotaApplicator;
import com.bscllc.throttlenetwork.monitor.BandwidthMonitor;
import com.bscllc.throttlenetwork.monitor.MetricsRegistry;
import com.bscllc.throttlenetwork.monitor.MetricsServer;
import com.bscllc.throttlenetwork.store.ConfigStore;
import com.bscllc.throttlenetwork.store.FileConfigStore;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.javalin.Javalin;
import io.javalin.json.JavalinJackson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;

public class App {

    private static final Logger log = LoggerFactory.getLogger(App.class);

    public static void main(String[] args) {
        AppConfig config = loadConfig(args);

        // Object mapper for Javalin
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        // Config store
        ClusterCapacity defaultCapacity = new ClusterCapacity(
                config.getTotalIngressBandwidthBytesPerSec(),
                config.getTotalEgressBandwidthBytesPerSec()
        );
        ConfigStore configStore = new FileConfigStore(
                Path.of(config.getPersistencePath()),
                defaultCapacity
        );
        configStore.load();

        // Core engine
        PolicyEngine policyEngine = new PolicyEngine(configStore);

        // Kafka adapter
        KafkaAdminAdapter kafkaAdmin = new KafkaAdminAdapter(config.toKafkaProperties());
        KafkaQuotaApplicator kafkaApplicator = new KafkaQuotaApplicator(kafkaAdmin);

        // K8S adapter
        K8sClientAdapter k8sClient = new K8sClientAdapter();
        K8sWorkloadApplicator k8sApplicator = new K8sWorkloadApplicator(k8sClient);

        // Metrics
        MetricsServer metricsServer = null;
        MetricsRegistry metricsRegistry = null;
        if (config.isMetricsEnabled()) {
            try {
                metricsServer = new MetricsServer(config.getMetricsPort());
                metricsServer.start();
                metricsRegistry = new MetricsRegistry(metricsServer.getRegistry(), configStore);
            } catch (IOException e) {
                log.error("Failed to start metrics server on port {}", config.getMetricsPort(), e);
            }
        }

        // Dispatcher
        ThrottleDispatcher dispatcher = new ThrottleDispatcher(kafkaApplicator, k8sApplicator, metricsRegistry);

        // Monitor
        BandwidthMonitor monitor = new BandwidthMonitor(configStore, config.getMonitorPollingIntervalSeconds(),
                metricsRegistry);
        monitor.start();

        // HTTP server
        final MetricsRegistry metricsRef2 = metricsRegistry;
        Javalin app = Javalin.create(javalinConfig -> {
            javalinConfig.jsonMapper(new JavalinJackson(mapper, false));
        });

        // Register metrics middleware (before controllers)
        if (metricsRef2 != null) {
            new MetricsMiddleware(metricsRef2).register(app);
        }

        // Register controllers
        new PolicyController(policyEngine, configStore, dispatcher).register(app);
        new TargetController(configStore, policyEngine, dispatcher).register(app);
        new BandwidthController(monitor).register(app);
        new ClusterController(configStore, policyEngine, dispatcher).register(app);

        // Global exception handler
        app.exception(Exception.class, (e, ctx) -> {
            log.error("Unhandled exception", e);
            ctx.status(500).json(new ErrorResponse(500, e.getMessage()));
        });

        // Shutdown hook
        final MetricsServer metricsRef = metricsServer;
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Shutting down...");
            app.stop();
            monitor.close();
            if (metricsRef != null) {
                metricsRef.close();
            }
            kafkaAdmin.close();
            k8sClient.close();
        }));

        app.start(config.getServerPort());
        log.info("throttle-network started on port {}", config.getServerPort());
    }

    private static AppConfig loadConfig(String[] args) {
        if (args.length > 0) {
            try {
                return AppConfig.load(Path.of(args[0]));
            } catch (IOException e) {
                log.error("Failed to load config from {}", args[0], e);
                System.exit(1);
            }
        }
        return AppConfig.loadFromClasspath("application.yaml");
    }
}
