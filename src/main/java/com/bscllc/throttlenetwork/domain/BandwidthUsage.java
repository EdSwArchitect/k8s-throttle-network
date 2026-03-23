package com.bscllc.throttlenetwork.domain;

import java.time.Instant;

public class BandwidthUsage {

    private String targetId;
    private TargetType targetType;
    private long currentIngressBytesPerSec;
    private long currentEgressBytesPerSec;
    private long limitIngressBytesPerSec;
    private long limitEgressBytesPerSec;
    private Instant timestamp;

    public BandwidthUsage() {
    }

    public BandwidthUsage(String targetId, TargetType targetType,
                          long currentIngressBytesPerSec, long currentEgressBytesPerSec,
                          long limitIngressBytesPerSec, long limitEgressBytesPerSec) {
        this.targetId = targetId;
        this.targetType = targetType;
        this.currentIngressBytesPerSec = currentIngressBytesPerSec;
        this.currentEgressBytesPerSec = currentEgressBytesPerSec;
        this.limitIngressBytesPerSec = limitIngressBytesPerSec;
        this.limitEgressBytesPerSec = limitEgressBytesPerSec;
        this.timestamp = Instant.now();
    }

    public String getTargetId() {
        return targetId;
    }

    public void setTargetId(String targetId) {
        this.targetId = targetId;
    }

    public TargetType getTargetType() {
        return targetType;
    }

    public void setTargetType(TargetType targetType) {
        this.targetType = targetType;
    }

    public long getCurrentIngressBytesPerSec() {
        return currentIngressBytesPerSec;
    }

    public void setCurrentIngressBytesPerSec(long currentIngressBytesPerSec) {
        this.currentIngressBytesPerSec = currentIngressBytesPerSec;
    }

    public long getCurrentEgressBytesPerSec() {
        return currentEgressBytesPerSec;
    }

    public void setCurrentEgressBytesPerSec(long currentEgressBytesPerSec) {
        this.currentEgressBytesPerSec = currentEgressBytesPerSec;
    }

    public long getLimitIngressBytesPerSec() {
        return limitIngressBytesPerSec;
    }

    public void setLimitIngressBytesPerSec(long limitIngressBytesPerSec) {
        this.limitIngressBytesPerSec = limitIngressBytesPerSec;
    }

    public long getLimitEgressBytesPerSec() {
        return limitEgressBytesPerSec;
    }

    public void setLimitEgressBytesPerSec(long limitEgressBytesPerSec) {
        this.limitEgressBytesPerSec = limitEgressBytesPerSec;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }
}
