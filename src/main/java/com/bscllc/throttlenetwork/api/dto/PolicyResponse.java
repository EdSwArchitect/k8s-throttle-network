package com.bscllc.throttlenetwork.api.dto;

import com.bscllc.throttlenetwork.domain.BandwidthLimit;
import com.bscllc.throttlenetwork.domain.Policy;

public record PolicyResponse(
        String id,
        String name,
        BandwidthLimit ingressLimit,
        BandwidthLimit egressLimit,
        String description
) {
    public static PolicyResponse from(Policy policy) {
        return new PolicyResponse(
                policy.getId(),
                policy.getName(),
                policy.getIngressLimit(),
                policy.getEgressLimit(),
                policy.getDescription()
        );
    }
}
