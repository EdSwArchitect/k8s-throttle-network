package com.bscllc.throttlenetwork.api;

import com.bscllc.throttlenetwork.monitor.MetricsRegistry;
import io.javalin.Javalin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.regex.Pattern;

public class MetricsMiddleware {

    private static final Logger log = LoggerFactory.getLogger(MetricsMiddleware.class);
    private static final String START_TIME_ATTR = "metrics-start-time";

    // Replace UUID path segments with {id} to prevent cardinality explosion
    private static final Pattern UUID_PATTERN = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private final MetricsRegistry metricsRegistry;

    public MetricsMiddleware(MetricsRegistry metricsRegistry) {
        this.metricsRegistry = metricsRegistry;
    }

    public void register(Javalin app) {
        app.before(ctx -> ctx.attribute(START_TIME_ATTR, System.nanoTime()));

        app.after(ctx -> {
            Long startTime = ctx.attribute(START_TIME_ATTR);
            if (startTime == null) {
                return;
            }

            String method = ctx.method().name();
            String path = normalizePath(ctx.path());
            int status = ctx.status().getCode();
            long durationNanos = System.nanoTime() - startTime;

            metricsRegistry.apiRequestCounter(method, path, status).increment();
            metricsRegistry.apiRequestTimer(method, path).record(Duration.ofNanos(durationNanos));
        });

        log.info("Metrics middleware registered");
    }

    static String normalizePath(String path) {
        return UUID_PATTERN.matcher(path).replaceAll("{id}");
    }
}
