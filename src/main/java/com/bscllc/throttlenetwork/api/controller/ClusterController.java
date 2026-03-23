package com.bscllc.throttlenetwork.api.controller;

import com.bscllc.throttlenetwork.api.dto.ClusterCapacityRequest;
import com.bscllc.throttlenetwork.api.dto.ErrorResponse;
import com.bscllc.throttlenetwork.dispatch.ThrottleDispatcher;
import com.bscllc.throttlenetwork.domain.ClusterCapacity;
import com.bscllc.throttlenetwork.domain.PolicyEngine;
import com.bscllc.throttlenetwork.domain.Target;
import com.bscllc.throttlenetwork.store.ConfigStore;
import io.javalin.Javalin;
import io.javalin.http.Context;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

public class ClusterController {

    private static final Logger log = LoggerFactory.getLogger(ClusterController.class);

    private final ConfigStore configStore;
    private final PolicyEngine policyEngine;
    private final ThrottleDispatcher dispatcher;

    public ClusterController(ConfigStore configStore, PolicyEngine policyEngine, ThrottleDispatcher dispatcher) {
        this.configStore = configStore;
        this.policyEngine = policyEngine;
        this.dispatcher = dispatcher;
    }

    public void register(Javalin app) {
        app.get("/api/v1/cluster/capacity", this::getCapacity);
        app.put("/api/v1/cluster/capacity", this::updateCapacity);
        app.get("/api/v1/health", this::health);
    }

    private void getCapacity(Context ctx) {
        ctx.json(configStore.getClusterCapacity());
    }

    private void updateCapacity(Context ctx) {
        ClusterCapacityRequest request = ctx.bodyAsClass(ClusterCapacityRequest.class);

        if (request.totalIngressBytesPerSec() <= 0 || request.totalEgressBytesPerSec() <= 0) {
            ctx.status(400).json(new ErrorResponse(400, "Capacity values must be positive"));
            return;
        }

        ClusterCapacity capacity = new ClusterCapacity(
                request.totalIngressBytesPerSec(),
                request.totalEgressBytesPerSec()
        );
        configStore.setClusterCapacity(capacity);

        // Recalculate all percentage-based policies
        List<Target> updatedTargets = policyEngine.recalculatePercentagePolicies();

        if (!updatedTargets.isEmpty()) {
            ThrottleDispatcher.DispatchResult result = dispatcher.applyAll(updatedTargets);
            if (result.hasFailures()) {
                log.warn("Some targets failed after capacity change: {}", result.failures());
                ctx.json(Map.of(
                        "capacity", capacity,
                        "recalculatedTargets", updatedTargets.size(),
                        "failures", result.failures()
                ));
                return;
            }
        }

        ctx.json(Map.of(
                "capacity", capacity,
                "recalculatedTargets", updatedTargets.size()
        ));
    }

    private void health(Context ctx) {
        ctx.json(Map.of("status", "UP"));
    }
}
