package com.bscllc.throttlenetwork.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.Objects;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public final class K8sWorkloadTarget implements Target {

    private String targetId;
    private String namespace;
    private String name;
    private WorkloadKind kind;
    private RestartStrategy restartStrategy;
    private String policyId;
    private long effectiveIngressRate;
    private long effectiveEgressRate;

    public K8sWorkloadTarget() {
    }

    public K8sWorkloadTarget(String namespace, String name, WorkloadKind kind, RestartStrategy restartStrategy) {
        this.targetId = UUID.randomUUID().toString();
        this.namespace = namespace;
        this.name = name;
        this.kind = kind;
        this.restartStrategy = restartStrategy;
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
        return TargetType.K8S_WORKLOAD;
    }

    public String getNamespace() {
        return namespace;
    }

    public void setNamespace(String namespace) {
        this.namespace = namespace;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public WorkloadKind getKind() {
        return kind;
    }

    public void setKind(WorkloadKind kind) {
        this.kind = kind;
    }

    public RestartStrategy getRestartStrategy() {
        return restartStrategy;
    }

    public void setRestartStrategy(RestartStrategy restartStrategy) {
        this.restartStrategy = restartStrategy;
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
        if (!(o instanceof K8sWorkloadTarget that)) return false;
        return Objects.equals(targetId, that.targetId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(targetId);
    }
}
