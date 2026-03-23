package com.bscllc.throttlenetwork.kafka;

import com.bscllc.throttlenetwork.domain.ConnectionType;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.common.quota.ClientQuotaAlteration;
import org.apache.kafka.common.quota.ClientQuotaEntity;
import org.apache.kafka.common.quota.ClientQuotaFilter;
import org.apache.kafka.common.quota.ClientQuotaFilterComponent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class KafkaAdminAdapter implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(KafkaAdminAdapter.class);
    private static final long TIMEOUT_SECONDS = 30;

    private final AdminClient adminClient;

    public KafkaAdminAdapter(Properties kafkaProperties) {
        this.adminClient = AdminClient.create(kafkaProperties);
    }

    public KafkaAdminAdapter(String bootstrapServers) {
        Properties props = new Properties();
        props.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        this.adminClient = AdminClient.create(props);
    }

    // Visible for testing
    KafkaAdminAdapter(AdminClient adminClient) {
        this.adminClient = adminClient;
    }

    public void applyQuota(String connectionId, ConnectionType connectionType,
                           long ingressBytesPerSec, long egressBytesPerSec)
            throws ExecutionException, InterruptedException, TimeoutException {

        ClientQuotaEntity entity = buildEntity(connectionId, connectionType);

        List<ClientQuotaAlteration.Op> ops = List.of(
                new ClientQuotaAlteration.Op("producer_byte_rate", (double) ingressBytesPerSec),
                new ClientQuotaAlteration.Op("consumer_byte_rate", (double) egressBytesPerSec)
        );

        ClientQuotaAlteration alteration = new ClientQuotaAlteration(entity, ops);
        adminClient.alterClientQuotas(List.of(alteration))
                .all()
                .get(TIMEOUT_SECONDS, TimeUnit.SECONDS);

        log.info("Applied quota for {} {}: ingress={} B/s, egress={} B/s",
                connectionType, connectionId, ingressBytesPerSec, egressBytesPerSec);
    }

    public void removeQuota(String connectionId, ConnectionType connectionType)
            throws ExecutionException, InterruptedException, TimeoutException {

        ClientQuotaEntity entity = buildEntity(connectionId, connectionType);

        List<ClientQuotaAlteration.Op> ops = List.of(
                new ClientQuotaAlteration.Op("producer_byte_rate", null),
                new ClientQuotaAlteration.Op("consumer_byte_rate", null)
        );

        ClientQuotaAlteration alteration = new ClientQuotaAlteration(entity, ops);
        adminClient.alterClientQuotas(List.of(alteration))
                .all()
                .get(TIMEOUT_SECONDS, TimeUnit.SECONDS);

        log.info("Removed quota for {} {}", connectionType, connectionId);
    }

    public Map<ClientQuotaEntity, Map<String, Double>> describeQuotas(ClientQuotaFilter filter)
            throws ExecutionException, InterruptedException, TimeoutException {
        return adminClient.describeClientQuotas(filter)
                .entities()
                .get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }

    public Map<ClientQuotaEntity, Map<String, Double>> describeAllQuotas()
            throws ExecutionException, InterruptedException, TimeoutException {
        return describeQuotas(ClientQuotaFilter.all());
    }

    private ClientQuotaEntity buildEntity(String connectionId, ConnectionType connectionType) {
        String entityType = switch (connectionType) {
            case CLIENT_ID -> ClientQuotaEntity.CLIENT_ID;
            case USER -> ClientQuotaEntity.USER;
        };
        return new ClientQuotaEntity(Map.of(entityType, connectionId));
    }

    @Override
    public void close() {
        adminClient.close();
    }
}
