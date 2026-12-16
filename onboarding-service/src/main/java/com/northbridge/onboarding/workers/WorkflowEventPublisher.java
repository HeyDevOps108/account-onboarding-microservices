package com.northbridge.onboarding.workers;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Wait for the existing Kafka acknowledgement before explicitly completing a Camunda job. */
@Component
@RequiredArgsConstructor
@Slf4j
public class WorkflowEventPublisher {

    private final KafkaTemplate<String, Object> kafka;

    // Camunda retains the job key when delivery or completion is retried. Keep the
    // identifier in the BPMN variables consistent with the first persisted event.
    static String jobReference(String prefix, String applicationId, long jobKey) {
        byte[] identity = (prefix + ":" + applicationId + ":" + jobKey).getBytes(StandardCharsets.UTF_8);
        return prefix + "-" + UUID.nameUUIDFromBytes(identity);
    }

    public void publish(String topic, String applicationId, Object event) {
        try {
            kafka.send(topic, applicationId, event).join();
        } catch (RuntimeException failure) {
            log.error("Kafka publish outcome uncertain for topic={} error={}", topic, failure.getClass().getSimpleName());
            // Kafka exceptions can embed the record, including personal details. Let Camunda
            // handle the failed job without publishing again in an application retry loop.
            throw new IllegalStateException("Workflow event publication failed for " + topic);
        }
    }
}
