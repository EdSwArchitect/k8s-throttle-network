package com.bscllc.throttlenetwork.api.dto;

public record ClusterCapacityRequest(
        long totalIngressBytesPerSec,
        long totalEgressBytesPerSec
) {
}
