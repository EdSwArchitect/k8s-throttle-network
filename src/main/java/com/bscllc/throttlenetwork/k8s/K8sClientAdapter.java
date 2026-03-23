package com.bscllc.throttlenetwork.k8s;

import com.bscllc.throttlenetwork.domain.WorkloadKind;
import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.api.model.PodTemplateSpec;
import io.fabric8.kubernetes.api.model.apps.DaemonSet;
import io.fabric8.kubernetes.api.model.apps.Deployment;
import io.fabric8.kubernetes.api.model.apps.StatefulSet;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClientBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

public class K8sClientAdapter implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(K8sClientAdapter.class);
    static final String INGRESS_ANNOTATION = "kubernetes.io/ingress-bandwidth";
    static final String EGRESS_ANNOTATION = "kubernetes.io/egress-bandwidth";

    private final KubernetesClient client;

    public K8sClientAdapter() {
        this.client = new KubernetesClientBuilder().build();
    }

    public K8sClientAdapter(KubernetesClient client) {
        this.client = client;
    }

    public void patchWorkloadAnnotations(String namespace, String name, WorkloadKind kind,
                                         long ingressBytesPerSec, long egressBytesPerSec) {
        String ingressRate = formatBandwidth(ingressBytesPerSec);
        String egressRate = formatBandwidth(egressBytesPerSec);

        switch (kind) {
            case DEPLOYMENT -> patchDeployment(namespace, name, ingressRate, egressRate);
            case STATEFULSET -> patchStatefulSet(namespace, name, ingressRate, egressRate);
            case DAEMONSET -> patchDaemonSet(namespace, name, ingressRate, egressRate);
            case POD -> patchPod(namespace, name, ingressRate, egressRate);
        }

        log.info("Patched {} {}/{} with ingress={}, egress={}", kind, namespace, name, ingressRate, egressRate);
    }

    public void removeWorkloadAnnotations(String namespace, String name, WorkloadKind kind) {
        switch (kind) {
            case DEPLOYMENT -> {
                Deployment deployment = client.apps().deployments()
                        .inNamespace(namespace).withName(name).get();
                if (deployment != null) {
                    PodTemplateSpec template = deployment.getSpec().getTemplate();
                    if (template.getMetadata().getAnnotations() != null) {
                        template.getMetadata().getAnnotations().remove(INGRESS_ANNOTATION);
                        template.getMetadata().getAnnotations().remove(EGRESS_ANNOTATION);
                    }
                    client.apps().deployments().inNamespace(namespace)
                            .withName(name).replace(deployment);
                }
            }
            case STATEFULSET -> {
                StatefulSet sts = client.apps().statefulSets()
                        .inNamespace(namespace).withName(name).get();
                if (sts != null) {
                    PodTemplateSpec template = sts.getSpec().getTemplate();
                    if (template.getMetadata().getAnnotations() != null) {
                        template.getMetadata().getAnnotations().remove(INGRESS_ANNOTATION);
                        template.getMetadata().getAnnotations().remove(EGRESS_ANNOTATION);
                    }
                    client.apps().statefulSets().inNamespace(namespace)
                            .withName(name).replace(sts);
                }
            }
            case DAEMONSET -> {
                DaemonSet ds = client.apps().daemonSets()
                        .inNamespace(namespace).withName(name).get();
                if (ds != null) {
                    PodTemplateSpec template = ds.getSpec().getTemplate();
                    if (template.getMetadata().getAnnotations() != null) {
                        template.getMetadata().getAnnotations().remove(INGRESS_ANNOTATION);
                        template.getMetadata().getAnnotations().remove(EGRESS_ANNOTATION);
                    }
                    client.apps().daemonSets().inNamespace(namespace)
                            .withName(name).replace(ds);
                }
            }
            case POD -> {
                Pod pod = client.pods().inNamespace(namespace).withName(name).get();
                if (pod != null && pod.getMetadata().getAnnotations() != null) {
                    pod.getMetadata().getAnnotations().remove(INGRESS_ANNOTATION);
                    pod.getMetadata().getAnnotations().remove(EGRESS_ANNOTATION);
                    client.pods().inNamespace(namespace).withName(name).replace(pod);
                }
            }
        }
        log.info("Removed bandwidth annotations from {} {}/{}", kind, namespace, name);
    }

    public boolean workloadExists(String namespace, String name, WorkloadKind kind) {
        return switch (kind) {
            case DEPLOYMENT -> client.apps().deployments()
                    .inNamespace(namespace).withName(name).get() != null;
            case STATEFULSET -> client.apps().statefulSets()
                    .inNamespace(namespace).withName(name).get() != null;
            case DAEMONSET -> client.apps().daemonSets()
                    .inNamespace(namespace).withName(name).get() != null;
            case POD -> client.pods()
                    .inNamespace(namespace).withName(name).get() != null;
        };
    }

    private void patchDeployment(String namespace, String name, String ingressRate, String egressRate) {
        Deployment deployment = client.apps().deployments()
                .inNamespace(namespace).withName(name).get();
        if (deployment == null) {
            throw new IllegalStateException("Deployment " + namespace + "/" + name + " not found");
        }
        PodTemplateSpec template = deployment.getSpec().getTemplate();
        Map<String, String> annotations = template.getMetadata().getAnnotations();
        if (annotations == null) {
            annotations = new HashMap<>();
            template.getMetadata().setAnnotations(annotations);
        }
        annotations.put(INGRESS_ANNOTATION, ingressRate);
        annotations.put(EGRESS_ANNOTATION, egressRate);
        client.apps().deployments().inNamespace(namespace).withName(name).replace(deployment);
    }

    private void patchStatefulSet(String namespace, String name, String ingressRate, String egressRate) {
        StatefulSet sts = client.apps().statefulSets()
                .inNamespace(namespace).withName(name).get();
        if (sts == null) {
            throw new IllegalStateException("StatefulSet " + namespace + "/" + name + " not found");
        }
        PodTemplateSpec template = sts.getSpec().getTemplate();
        Map<String, String> annotations = template.getMetadata().getAnnotations();
        if (annotations == null) {
            annotations = new HashMap<>();
            template.getMetadata().setAnnotations(annotations);
        }
        annotations.put(INGRESS_ANNOTATION, ingressRate);
        annotations.put(EGRESS_ANNOTATION, egressRate);
        client.apps().statefulSets().inNamespace(namespace).withName(name).replace(sts);
    }

    private void patchDaemonSet(String namespace, String name, String ingressRate, String egressRate) {
        DaemonSet ds = client.apps().daemonSets()
                .inNamespace(namespace).withName(name).get();
        if (ds == null) {
            throw new IllegalStateException("DaemonSet " + namespace + "/" + name + " not found");
        }
        PodTemplateSpec template = ds.getSpec().getTemplate();
        Map<String, String> annotations = template.getMetadata().getAnnotations();
        if (annotations == null) {
            annotations = new HashMap<>();
            template.getMetadata().setAnnotations(annotations);
        }
        annotations.put(INGRESS_ANNOTATION, ingressRate);
        annotations.put(EGRESS_ANNOTATION, egressRate);
        client.apps().daemonSets().inNamespace(namespace).withName(name).replace(ds);
    }

    private void patchPod(String namespace, String name, String ingressRate, String egressRate) {
        Pod pod = client.pods().inNamespace(namespace).withName(name).get();
        if (pod == null) {
            throw new IllegalStateException("Pod " + namespace + "/" + name + " not found");
        }
        Map<String, String> annotations = pod.getMetadata().getAnnotations();
        if (annotations == null) {
            annotations = new HashMap<>();
            pod.getMetadata().setAnnotations(annotations);
        }
        annotations.put(INGRESS_ANNOTATION, ingressRate);
        annotations.put(EGRESS_ANNOTATION, egressRate);
        client.pods().inNamespace(namespace).withName(name).replace(pod);
    }

    static String formatBandwidth(long bytesPerSec) {
        if (bytesPerSec >= 1_073_741_824 && bytesPerSec % 1_073_741_824 == 0) {
            return (bytesPerSec / 1_073_741_824) + "G";
        } else if (bytesPerSec >= 1_048_576 && bytesPerSec % 1_048_576 == 0) {
            return (bytesPerSec / 1_048_576) + "M";
        } else if (bytesPerSec >= 1_024 && bytesPerSec % 1_024 == 0) {
            return (bytesPerSec / 1_024) + "K";
        }
        return bytesPerSec + "";
    }

    @Override
    public void close() {
        client.close();
    }
}
