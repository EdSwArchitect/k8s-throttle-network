package com.bscllc.throttlenetwork.api.controller;

import com.bscllc.throttlenetwork.api.dto.*;
import com.bscllc.throttlenetwork.dispatch.ThrottleDispatcher;
import com.bscllc.throttlenetwork.domain.*;
import com.bscllc.throttlenetwork.store.ConfigStore;
import io.javalin.Javalin;
import io.javalin.http.Context;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public class TargetController {

    private static final Logger log = LoggerFactory.getLogger(TargetController.class);

    private final ConfigStore configStore;
    private final PolicyEngine policyEngine;
    private final ThrottleDispatcher dispatcher;

    public TargetController(ConfigStore configStore, PolicyEngine policyEngine, ThrottleDispatcher dispatcher) {
        this.configStore = configStore;
        this.policyEngine = policyEngine;
        this.dispatcher = dispatcher;
    }

    public void register(Javalin app) {
        app.get("/api/v1/targets", this::listTargets);
        app.get("/api/v1/targets/kafka", this::listKafkaTargets);
        app.get("/api/v1/targets/k8s", this::listK8sTargets);
        app.post("/api/v1/targets", this::createTarget);
        app.put("/api/v1/targets/{targetId}/policy", this::assignPolicy);
        app.delete("/api/v1/targets/{targetId}", this::deleteTarget);
    }

    private void listTargets(Context ctx) {
        List<TargetResponse> responses = configStore.getAllTargets().stream()
                .map(TargetResponse::from)
                .toList();
        ctx.json(responses);
    }

    private void listKafkaTargets(Context ctx) {
        List<TargetResponse> responses = configStore.getTargetsByType(TargetType.KAFKA).stream()
                .map(TargetResponse::from)
                .toList();
        ctx.json(responses);
    }

    private void listK8sTargets(Context ctx) {
        List<TargetResponse> responses = configStore.getTargetsByType(TargetType.K8S_WORKLOAD).stream()
                .map(TargetResponse::from)
                .toList();
        ctx.json(responses);
    }

    private void createTarget(Context ctx) {
        try {
            TargetRequest request = ctx.bodyAsClass(TargetRequest.class);
            Target target = request.toTarget();
            configStore.saveTarget(target);
            ctx.status(201).json(TargetResponse.from(target));
        } catch (IllegalArgumentException e) {
            ctx.status(400).json(new ErrorResponse(400, e.getMessage()));
        }
    }

    private void assignPolicy(Context ctx) {
        String targetId = ctx.pathParam("targetId");
        PolicyAssignmentRequest request = ctx.bodyAsClass(PolicyAssignmentRequest.class);

        try {
            Target target = policyEngine.assignPolicy(targetId, request.policyId());
            dispatcher.apply(target);
            ctx.json(TargetResponse.from(target));
        } catch (IllegalArgumentException e) {
            ctx.status(404).json(new ErrorResponse(404, e.getMessage()));
        } catch (RuntimeException e) {
            log.error("Failed to apply throttle for target {}", targetId, e);
            ctx.status(503).json(new ErrorResponse(503, "Failed to apply throttle: " + e.getMessage()));
        }
    }

    private void deleteTarget(Context ctx) {
        String targetId = ctx.pathParam("targetId");
        Target target = configStore.getTarget(targetId);
        if (target == null) {
            ctx.status(404).json(new ErrorResponse(404, "Target not found: " + targetId));
            return;
        }

        try {
            if (target.getPolicyId() != null) {
                dispatcher.remove(target);
            }
        } catch (RuntimeException e) {
            log.warn("Failed to remove throttle for target {} during deletion: {}", targetId, e.getMessage());
        }

        configStore.deleteTarget(targetId);
        ctx.status(204);
    }
}
