package com.bscllc.throttlenetwork.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.Objects;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public final class KafkaTarget implements Target {

    private String targetId;
    private String connectionId;
    private ConnectionType connectionType;
    private String policyId;
    private long effectiveIngressRate;
    private long effectiveEgressRate;

    public KafkaTarget() {
    }

    public KafkaTarget(String connectionId, ConnectionType connectionType) {
        this.targetId = UUID.randomUUID().toString();
        this.connectionId = connectionId;
        this.connectionType = connectionType;
    }

    @Override
    public String getTargetId() {
        return targetId;
    }

    public void setTargetId(String targetId) {
        this.targetId = targetId;
    }

    @Override
    public TargetType getTargetType() {
        return TargetType.KAFKA;
    }

    public String getConnectionId() {
        return connectionId;
    }

    public void setConnectionId(String connectionId) {
        this.connectionId = connectionId;
    }

    public ConnectionType getConnectionType() {
        return connectionType;
    }

    public void setConnectionType(ConnectionType connectionType) {
        this.connectionType = connectionType;
    }

    @Override
    public String getPolicyId() {
        return policyId;
    }

    @Override
    public void setPolicyId(String policyId) {
        this.policyId = policyId;
    }

    @Override
    public long getEffectiveIngressRate() {
        return effectiveIngressRate;
    }

    @Override
    public void setEffectiveIngressRate(long rate) {
        this.effectiveIngressRate = rate;
    }

    @Override
    public long getEffectiveEgressRate() {
        return effectiveEgressRate;
    }

    @Override
    public void setEffectiveEgressRate(long rate) {
        this.effectiveEgressRate = rate;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof KafkaTarget that)) return false;
        return Objects.equals(targetId, that.targetId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(targetId);
    }
}
