package com.bscllc.throttlenetwork.config;

import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public class AppConfig {

    private int serverPort = 8080;
    private String kafkaBootstrapServers = "localhost:9092";
    private String kafkaSecurityProtocol = "PLAINTEXT";
    private String kafkaSaslMechanism;
    private String kafkaSaslJaasConfig;
    private String kubeconfigPath;
    private List<String> managedNamespaces = List.of();
    private long totalIngressBandwidthBytesPerSec = 1_073_741_824L; // 1 GB/s
    private long totalEgressBandwidthBytesPerSec = 1_073_741_824L;  // 1 GB/s
    private int monitorPollingIntervalSeconds = 30;
    private String persistencePath = "config.json";
    private boolean metricsEnabled = true;
    private int metricsPort = 9090;

    public static AppConfig load(Path path) throws IOException {
        try (InputStream is = Files.newInputStream(path)) {
            return parse(is);
        }
    }

    public static AppConfig loadFromClasspath(String resource) {
        try (InputStream is = AppConfig.class.getClassLoader().getResourceAsStream(resource)) {
            if (is == null) {
                return new AppConfig();
            }
            return parse(is);
        } catch (IOException e) {
            return new AppConfig();
        }
    }

    @SuppressWarnings("unchecked")
    private static AppConfig parse(InputStream is) {
        Yaml yaml = new Yaml();
        Map<String, Object> root = yaml.load(is);
        AppConfig config = new AppConfig();

        if (root == null) return config;

        Map<String, Object> server = (Map<String, Object>) root.get("server");
        if (server != null) {
            config.serverPort = getInt(server, "port", config.serverPort);
        }

        Map<String, Object> kafka = (Map<String, Object>) root.get("kafka");
        if (kafka != null) {
            config.kafkaBootstrapServers = getString(kafka, "bootstrap-servers", config.kafkaBootstrapServers);
            config.kafkaSecurityProtocol = getString(kafka, "security-protocol", config.kafkaSecurityProtocol);
            config.kafkaSaslMechanism = getString(kafka, "sasl-mechanism", config.kafkaSaslMechanism);
            config.kafkaSaslJaasConfig = getString(kafka, "sasl-jaas-config", config.kafkaSaslJaasConfig);
        }

        Map<String, Object> kubernetes = (Map<String, Object>) root.get("kubernetes");
        if (kubernetes != null) {
            config.kubeconfigPath = getString(kubernetes, "kubeconfig-path", config.kubeconfigPath);
            List<String> ns = (List<String>) kubernetes.get("managed-namespaces");
            if (ns != null) {
                config.managedNamespaces = ns;
            }
        }

        Map<String, Object> cluster = (Map<String, Object>) root.get("cluster");
        if (cluster != null) {
            config.totalIngressBandwidthBytesPerSec = getLong(cluster, "total-ingress-bandwidth-bytes-per-sec",
                    config.totalIngressBandwidthBytesPerSec);
            config.totalEgressBandwidthBytesPerSec = getLong(cluster, "total-egress-bandwidth-bytes-per-sec",
                    config.totalEgressBandwidthBytesPerSec);
        }

        Map<String, Object> monitor = (Map<String, Object>) root.get("monitor");
        if (monitor != null) {
            config.monitorPollingIntervalSeconds = getInt(monitor, "polling-interval-seconds",
                    config.monitorPollingIntervalSeconds);
        }

        Map<String, Object> store = (Map<String, Object>) root.get("store");
        if (store != null) {
            config.persistencePath = getString(store, "persistence-path", config.persistencePath);
        }

        Map<String, Object> metrics = (Map<String, Object>) root.get("metrics");
        if (metrics != null) {
            config.metricsEnabled = getBoolean(metrics, "enabled", config.metricsEnabled);
            config.metricsPort = getInt(metrics, "port", config.metricsPort);
        }

        // Also accept env var overrides for container deployments
        String metricsEnabledEnv = System.getenv("METRICS_ENABLED");
        if (metricsEnabledEnv != null) {
            config.metricsEnabled = Boolean.parseBoolean(metricsEnabledEnv);
        }
        String metricsPortEnv = System.getenv("METRICS_PORT");
        if (metricsPortEnv != null) {
            config.metricsPort = Integer.parseInt(metricsPortEnv);
        }

        return config;
    }

    private static String getString(Map<String, Object> map, String key, String defaultValue) {
        Object val = map.get(key);
        return val != null ? val.toString() : defaultValue;
    }

    private static int getInt(Map<String, Object> map, String key, int defaultValue) {
        Object val = map.get(key);
        if (val instanceof Number n) return n.intValue();
        return defaultValue;
    }

    private static boolean getBoolean(Map<String, Object> map, String key, boolean defaultValue) {
        Object val = map.get(key);
        if (val instanceof Boolean b) return b;
        if (val != null) return Boolean.parseBoolean(val.toString());
        return defaultValue;
    }

    private static long getLong(Map<String, Object> map, String key, long defaultValue) {
        Object val = map.get(key);
        if (val instanceof Number n) return n.longValue();
        return defaultValue;
    }

    // Getters

    public int getServerPort() { return serverPort; }
    public String getKafkaBootstrapServers() { return kafkaBootstrapServers; }
    public String getKafkaSecurityProtocol() { return kafkaSecurityProtocol; }
    public String getKafkaSaslMechanism() { return kafkaSaslMechanism; }
    public String getKafkaSaslJaasConfig() { return kafkaSaslJaasConfig; }
    public String getKubeconfigPath() { return kubeconfigPath; }
    public List<String> getManagedNamespaces() { return managedNamespaces; }
    public long getTotalIngressBandwidthBytesPerSec() { return totalIngressBandwidthBytesPerSec; }
    public long getTotalEgressBandwidthBytesPerSec() { return totalEgressBandwidthBytesPerSec; }
    public int getMonitorPollingIntervalSeconds() { return monitorPollingIntervalSeconds; }
    public String getPersistencePath() { return persistencePath; }
    public boolean isMetricsEnabled() { return metricsEnabled; }
    public int getMetricsPort() { return metricsPort; }

    public java.util.Properties toKafkaProperties() {
        java.util.Properties props = new java.util.Properties();
        props.put("bootstrap.servers", kafkaBootstrapServers);
        props.put("security.protocol", kafkaSecurityProtocol);
        if (kafkaSaslMechanism != null) {
            props.put("sasl.mechanism", kafkaSaslMechanism);
        }
        if (kafkaSaslJaasConfig != null) {
            props.put("sasl.jaas.config", kafkaSaslJaasConfig);
        }
        return props;
    }
}
