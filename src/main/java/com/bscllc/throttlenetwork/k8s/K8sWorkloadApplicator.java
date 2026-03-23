package com.bscllc.throttlenetwork.k8s;

import com.bscllc.throttlenetwork.domain.K8sWorkloadTarget;
import com.bscllc.throttlenetwork.domain.Target;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class K8sWorkloadApplicator {

    private static final Logger log = LoggerFactory.getLogger(K8sWorkloadApplicator.class);

    private final K8sClientAdapter clientAdapter;

    public K8sWorkloadApplicator(K8sClientAdapter clientAdapter) {
        this.clientAdapter = clientAdapter;
    }

    public void apply(Target target) {
        if (!(target instanceof K8sWorkloadTarget workload)) {
            throw new IllegalArgumentException(
                    "Expected K8sWorkloadTarget but got " + target.getClass().getSimpleName());
        }

        if (!clientAdapter.workloadExists(workload.getNamespace(), workload.getName(), workload.getKind())) {
            throw new IllegalStateException(
                    workload.getKind() + " " + workload.getNamespace() + "/" + workload.getName() + " not found");
        }

        clientAdapter.patchWorkloadAnnotations(
                workload.getNamespace(),
                workload.getName(),
                workload.getKind(),
                workload.getEffectiveIngressRate(),
                workload.getEffectiveEgressRate()
        );

        log.info("Applied bandwidth limits to {} {}/{}: ingress={} B/s, egress={} B/s",
                workload.getKind(), workload.getNamespace(), workload.getName(),
                workload.getEffectiveIngressRate(), workload.getEffectiveEgressRate());
    }

    public void remove(Target target) {
        if (!(target instanceof K8sWorkloadTarget workload)) {
            throw new IllegalArgumentException(
                    "Expected K8sWorkloadTarget but got " + target.getClass().getSimpleName());
        }

        clientAdapter.removeWorkloadAnnotations(
                workload.getNamespace(),
                workload.getName(),
                workload.getKind()
        );
    }
}
