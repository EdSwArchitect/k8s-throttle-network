package com.bscllc.throttlenetwork.store;

import com.bscllc.throttlenetwork.domain.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class FileConfigStore implements ConfigStore {

    private static final Logger log = LoggerFactory.getLogger(FileConfigStore.class);

    private final Path persistencePath;
    private final ObjectMapper mapper;
    private final Map<String, Policy> policies = new ConcurrentHashMap<>();
    private final Map<String, Target> targets = new ConcurrentHashMap<>();
    private volatile ClusterCapacity clusterCapacity;

    public FileConfigStore(Path persistencePath, ClusterCapacity defaultCapacity) {
        this.persistencePath = persistencePath;
        this.clusterCapacity = defaultCapacity;
        this.mapper = new ObjectMapper();
        this.mapper.registerModule(new JavaTimeModule());
        this.mapper.enable(SerializationFeature.INDENT_OUTPUT);
    }

    @Override
    public void savePolicy(Policy policy) {
        policies.put(policy.getId(), policy);
        persist();
    }

    @Override
    public Policy getPolicy(String policyId) {
        return policies.get(policyId);
    }

    @Override
    public List<Policy> getAllPolicies() {
        return new ArrayList<>(policies.values());
    }

    @Override
    public void deletePolicy(String policyId) {
        policies.remove(policyId);
        persist();
    }

    @Override
    public void saveTarget(Target target) {
        targets.put(target.getTargetId(), target);
        persist();
    }

    @Override
    public Target getTarget(String targetId) {
        return targets.get(targetId);
    }

    @Override
    public List<Target> getAllTargets() {
        return new ArrayList<>(targets.values());
    }

    @Override
    public List<Target> getTargetsByType(TargetType type) {
        return targets.values().stream()
                .filter(t -> t.getTargetType() == type)
                .toList();
    }

    @Override
    public List<Target> getTargetsByPolicy(String policyId) {
        return targets.values().stream()
                .filter(t -> policyId.equals(t.getPolicyId()))
                .toList();
    }

    @Override
    public void deleteTarget(String targetId) {
        targets.remove(targetId);
        persist();
    }

    @Override
    public ClusterCapacity getClusterCapacity() {
        return clusterCapacity;
    }

    @Override
    public void setClusterCapacity(ClusterCapacity capacity) {
        this.clusterCapacity = capacity;
        persist();
    }

    @Override
    public synchronized void persist() {
        try {
            Files.createDirectories(persistencePath.getParent());
            StoreSnapshot snapshot = new StoreSnapshot(
                    new ArrayList<>(policies.values()),
                    new ArrayList<>(targets.values()),
                    clusterCapacity
            );
            mapper.writeValue(persistencePath.toFile(), snapshot);
            log.debug("Persisted config to {}", persistencePath);
        } catch (IOException e) {
            log.error("Failed to persist config to {}", persistencePath, e);
        }
    }

    @Override
    public synchronized void load() {
        if (!Files.exists(persistencePath)) {
            log.info("No existing config at {}, starting fresh", persistencePath);
            return;
        }
        try {
            StoreSnapshot snapshot = mapper.readValue(persistencePath.toFile(), StoreSnapshot.class);
            policies.clear();
            targets.clear();
            if (snapshot.policies() != null) {
                snapshot.policies().forEach(p -> policies.put(p.getId(), p));
            }
            if (snapshot.targets() != null) {
                snapshot.targets().forEach(t -> targets.put(t.getTargetId(), t));
            }
            if (snapshot.clusterCapacity() != null) {
                this.clusterCapacity = snapshot.clusterCapacity();
            }
            log.info("Loaded config from {}: {} policies, {} targets",
                    persistencePath, policies.size(), targets.size());
        } catch (IOException e) {
            log.error("Failed to load config from {}", persistencePath, e);
        }
    }

    record StoreSnapshot(List<Policy> policies, List<Target> targets, ClusterCapacity clusterCapacity) {
    }
}
