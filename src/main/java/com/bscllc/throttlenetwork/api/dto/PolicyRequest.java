package com.bscllc.throttlenetwork.api.dto;

import com.bscllc.throttlenetwork.domain.BandwidthLimit;

public record PolicyRequest(
        String name,
        BandwidthLimit ingressLimit,
        BandwidthLimit egressLimit,
        String description
) {
}
