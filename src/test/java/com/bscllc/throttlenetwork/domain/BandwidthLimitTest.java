package com.bscllc.throttlenetwork.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BandwidthLimitTest {

    @Test
    void absoluteLimitEffectiveRateReturnsValue() {
        BandwidthLimit limit = new BandwidthLimit(BandwidthLimitType.ABSOLUTE, 1_048_576);
        assertEquals(1_048_576, limit.effectiveRate());
    }

    @Test
    void percentageLimitEffectiveRateReturnsResolved() {
        BandwidthLimit limit = new BandwidthLimit(BandwidthLimitType.PERCENTAGE, 2500);
        limit.setResolved(268_435_456);
        assertEquals(268_435_456, limit.effectiveRate());
    }

    @Test
    void validateRejectsNegativeValue() {
        BandwidthLimit limit = new BandwidthLimit(BandwidthLimitType.ABSOLUTE, -1);
        assertThrows(IllegalArgumentException.class, limit::validate);
    }

    @Test
    void validateRejectsPercentageOver100() {
        BandwidthLimit limit = new BandwidthLimit(BandwidthLimitType.PERCENTAGE, 10_001);
        assertThrows(IllegalArgumentException.class, limit::validate);
    }

    @Test
    void validateAcceptsMaxPercentage() {
        BandwidthLimit limit = new BandwidthLimit(BandwidthLimitType.PERCENTAGE, 10_000);
        assertDoesNotThrow(limit::validate);
    }

    @Test
    void validateRejectsNullType() {
        BandwidthLimit limit = new BandwidthLimit();
        limit.setValue(100);
        assertThrows(NullPointerException.class, limit::validate);
    }
}
