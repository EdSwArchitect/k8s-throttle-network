package com.bscllc.throttlenetwork.store;

import com.bscllc.throttlenetwork.domain.*;

import java.util.List;

public interface ConfigStore {

    // Policies
    void savePolicy(Policy policy);

    Policy getPolicy(String policyId);

    List<Policy> getAllPolicies();

    void deletePolicy(String policyId);

    // Targets
    void saveTarget(Target target);

    Target getTarget(String targetId);

    List<Target> getAllTargets();

    List<Target> getTargetsByType(TargetType type);

    List<Target> getTargetsByPolicy(String policyId);

    void deleteTarget(String targetId);

    // Cluster capacity
    ClusterCapacity getClusterCapacity();

    void setClusterCapacity(ClusterCapacity capacity);

    // Persistence
    void persist();

    void load();
}
