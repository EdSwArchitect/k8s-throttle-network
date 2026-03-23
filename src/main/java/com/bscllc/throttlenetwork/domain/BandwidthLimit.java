package com.bscllc.throttlenetwork.domain;

import java.util.Objects;

public class BandwidthLimit {

    private BandwidthLimitType type;
    private long value;
    private long resolved;

    public BandwidthLimit() {
    }

    public BandwidthLimit(BandwidthLimitType type, long value) {
        this.type = type;
        this.value = value;
        this.resolved = type == BandwidthLimitType.ABSOLUTE ? value : 0;
    }

    public BandwidthLimitType getType() {
        return type;
    }

    public void setType(BandwidthLimitType type) {
        this.type = type;
    }

    public long getValue() {
        return value;
    }

    public void setValue(long value) {
        this.value = value;
    }

    public long getResolved() {
        return resolved;
    }

    public void setResolved(long resolved) {
        this.resolved = resolved;
    }

    public long effectiveRate() {
        return type == BandwidthLimitType.ABSOLUTE ? value : resolved;
    }

    public void validate() {
        Objects.requireNonNull(type, "Bandwidth limit type must not be null");
        if (value < 0) {
            throw new IllegalArgumentException("Bandwidth limit value must not be negative");
        }
        if (type == BandwidthLimitType.PERCENTAGE && value > 10_000) {
            throw new IllegalArgumentException("Percentage value must not exceed 10000 basis points (100%)");
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BandwidthLimit that)) return false;
        return value == that.value && type == that.type;
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, value);
    }
}
