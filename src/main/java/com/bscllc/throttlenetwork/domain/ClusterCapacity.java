package com.bscllc.throttlenetwork.domain;

public class ClusterCapacity {

    private long totalIngressBytesPerSec;
    private long totalEgressBytesPerSec;

    public ClusterCapacity() {
    }

    public ClusterCapacity(long totalIngressBytesPerSec, long totalEgressBytesPerSec) {
        this.totalIngressBytesPerSec = totalIngressBytesPerSec;
        this.totalEgressBytesPerSec = totalEgressBytesPerSec;
    }

    public long getTotalIngressBytesPerSec() {
        return totalIngressBytesPerSec;
    }

    public void setTotalIngressBytesPerSec(long totalIngressBytesPerSec) {
        this.totalIngressBytesPerSec = totalIngressBytesPerSec;
    }

    public long getTotalEgressBytesPerSec() {
        return totalEgressBytesPerSec;
    }

    public void setTotalEgressBytesPerSec(long totalEgressBytesPerSec) {
        this.totalEgressBytesPerSec = totalEgressBytesPerSec;
    }
}
