package com.bscllc.throttlenetwork.domain;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "@type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = KafkaTarget.class, name = "kafka"),
        @JsonSubTypes.Type(value = K8sWorkloadTarget.class, name = "k8s_workload")
})
public sealed interface Target permits KafkaTarget, K8sWorkloadTarget {

    String getTargetId();

    TargetType getTargetType();

    String getPolicyId();

    void setPolicyId(String policyId);

    long getEffectiveIngressRate();

    void setEffectiveIngressRate(long rate);

    long getEffectiveEgressRate();

    void setEffectiveEgressRate(long rate);
}
