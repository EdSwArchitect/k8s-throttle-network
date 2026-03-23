package com.bscllc.throttlenetwork.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PolicyTest {

    @Test
    void validateAcceptsValidPolicy() {
        Policy policy = new Policy(
                "test-policy",
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 1_000_000),
                new BandwidthLimit(BandwidthLimitType.PERCENTAGE, 5000),
                "A test policy"
        );
        assertDoesNotThrow(policy::validate);
    }

    @Test
    void validateRejectsBlankName() {
        Policy policy = new Policy(
                "  ",
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 1_000_000),
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 1_000_000),
                null
        );
        assertThrows(IllegalArgumentException.class, policy::validate);
    }

    @Test
    void validateRejectsNullIngress() {
        Policy policy = new Policy("test", null,
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 100), null);
        policy.setIngressLimit(null);
        assertThrows(NullPointerException.class, policy::validate);
    }

    @Test
    void constructorGeneratesId() {
        Policy policy = new Policy("name",
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 100),
                new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 100),
                null);
        assertNotNull(policy.getId());
        assertFalse(policy.getId().isEmpty());
    }
}
