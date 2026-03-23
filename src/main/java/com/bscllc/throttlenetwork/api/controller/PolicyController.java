package com.bscllc.throttlenetwork.api.controller;

import com.bscllc.throttlenetwork.api.dto.ErrorResponse;
import com.bscllc.throttlenetwork.api.dto.PolicyRequest;
import com.bscllc.throttlenetwork.api.dto.PolicyResponse;
import com.bscllc.throttlenetwork.dispatch.ThrottleDispatcher;
import com.bscllc.throttlenetwork.domain.Policy;
import com.bscllc.throttlenetwork.domain.PolicyEngine;
import com.bscllc.throttlenetwork.domain.Target;
import com.bscllc.throttlenetwork.store.ConfigStore;
import io.javalin.Javalin;
import io.javalin.http.Context;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public class PolicyController {

    private static final Logger log = LoggerFactory.getLogger(PolicyController.class);

    private final PolicyEngine policyEngine;
    private final ConfigStore configStore;
    private final ThrottleDispatcher dispatcher;

    public PolicyController(PolicyEngine policyEngine, ConfigStore configStore, ThrottleDispatcher dispatcher) {
        this.policyEngine = policyEngine;
        this.configStore = configStore;
        this.dispatcher = dispatcher;
    }

    public void register(Javalin app) {
        app.get("/api/v1/policies", this::listPolicies);
        app.get("/api/v1/policies/{id}", this::getPolicy);
        app.post("/api/v1/policies", this::createPolicy);
        app.put("/api/v1/policies/{id}", this::updatePolicy);
        app.delete("/api/v1/policies/{id}", this::deletePolicy);
    }

    private void listPolicies(Context ctx) {
        List<PolicyResponse> responses = configStore.getAllPolicies().stream()
                .map(PolicyResponse::from)
                .toList();
        ctx.json(responses);
    }

    private void getPolicy(Context ctx) {
        String id = ctx.pathParam("id");
        Policy policy = configStore.getPolicy(id);
        if (policy == null) {
            ctx.status(404).json(new ErrorResponse(404, "Policy not found: " + id));
            return;
        }
        ctx.json(PolicyResponse.from(policy));
    }

    private void createPolicy(Context ctx) {
        PolicyRequest request = ctx.bodyAsClass(PolicyRequest.class);
        Policy policy = new Policy(request.name(), request.ingressLimit(), request.egressLimit(), request.description());
        try {
            policyEngine.createPolicy(policy);
            ctx.status(201).json(PolicyResponse.from(policy));
        } catch (IllegalArgumentException e) {
            ctx.status(400).json(new ErrorResponse(400, e.getMessage()));
        }
    }

    private void updatePolicy(Context ctx) {
        String id = ctx.pathParam("id");
        PolicyRequest request = ctx.bodyAsClass(PolicyRequest.class);
        Policy updated = new Policy(request.name(), request.ingressLimit(), request.egressLimit(), request.description());

        try {
            Policy policy = policyEngine.updatePolicy(id, updated);

            // Re-apply to all targets using this policy
            List<Target> affectedTargets = configStore.getTargetsByPolicy(id);
            for (Target target : affectedTargets) {
                target.setEffectiveIngressRate(policy.getIngressLimit().effectiveRate());
                target.setEffectiveEgressRate(policy.getEgressLimit().effectiveRate());
                configStore.saveTarget(target);
            }

            ThrottleDispatcher.DispatchResult result = dispatcher.applyAll(affectedTargets);
            if (result.hasFailures()) {
                log.warn("Some targets failed to update for policy {}: {}", id, result.failures());
            }

            ctx.json(PolicyResponse.from(policy));
        } catch (IllegalArgumentException e) {
            ctx.status(404).json(new ErrorResponse(404, e.getMessage()));
        }
    }

    private void deletePolicy(Context ctx) {
        String id = ctx.pathParam("id");
        try {
            policyEngine.deletePolicy(id);
            ctx.status(204);
        } catch (IllegalArgumentException e) {
            ctx.status(404).json(new ErrorResponse(404, e.getMessage()));
        } catch (IllegalStateException e) {
            ctx.status(409).json(new ErrorResponse(409, e.getMessage()));
        }
    }
}
