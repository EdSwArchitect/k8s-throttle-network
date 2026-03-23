package com.bscllc.throttlenetwork.domain;

import java.util.Objects;
import java.util.UUID;

public class Policy {

    private String id;
    private String name;
    private BandwidthLimit ingressLimit;
    private BandwidthLimit egressLimit;
    private String description;

    public Policy() {
    }

    public Policy(String name, BandwidthLimit ingressLimit, BandwidthLimit egressLimit, String description) {
        this.id = UUID.randomUUID().toString();
        this.name = name;
        this.ingressLimit = ingressLimit;
        this.egressLimit = egressLimit;
        this.description = description;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public BandwidthLimit getIngressLimit() {
        return ingressLimit;
    }

    public void setIngressLimit(BandwidthLimit ingressLimit) {
        this.ingressLimit = ingressLimit;
    }

    public BandwidthLimit getEgressLimit() {
        return egressLimit;
    }

    public void setEgressLimit(BandwidthLimit egressLimit) {
        this.egressLimit = egressLimit;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void validate() {
        Objects.requireNonNull(name, "Policy name must not be null");
        if (name.isBlank()) {
            throw new IllegalArgumentException("Policy name must not be blank");
        }
        Objects.requireNonNull(ingressLimit, "Ingress limit must not be null");
        Objects.requireNonNull(egressLimit, "Egress limit must not be null");
        ingressLimit.validate();
        egressLimit.validate();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Policy policy)) return false;
        return Objects.equals(id, policy.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
