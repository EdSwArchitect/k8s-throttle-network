package com.bscllc.throttlenetwork.api.controller;

import com.bscllc.throttlenetwork.domain.BandwidthUsage;
import com.bscllc.throttlenetwork.domain.TargetType;
import com.bscllc.throttlenetwork.monitor.BandwidthMonitor;
import io.javalin.Javalin;
import io.javalin.http.Context;

import java.util.List;

public class BandwidthController {

    private final BandwidthMonitor monitor;

    public BandwidthController(BandwidthMonitor monitor) {
        this.monitor = monitor;
    }

    public void register(Javalin app) {
        app.get("/api/v1/bandwidth", this::getAllUsage);
        app.get("/api/v1/bandwidth/kafka", this::getKafkaUsage);
        app.get("/api/v1/bandwidth/k8s", this::getK8sUsage);
    }

    private void getAllUsage(Context ctx) {
        List<BandwidthUsage> usage = monitor.getAllUsage();
        ctx.json(usage);
    }

    private void getKafkaUsage(Context ctx) {
        List<BandwidthUsage> usage = monitor.getUsageByType(TargetType.KAFKA);
        ctx.json(usage);
    }

    private void getK8sUsage(Context ctx) {
        List<BandwidthUsage> usage = monitor.getUsageByType(TargetType.K8S_WORKLOAD);
        ctx.json(usage);
    }
}
