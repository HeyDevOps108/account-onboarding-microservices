package com.northbridge.onboarding.workers;

import com.northbridge.common.events.DocumentSigningRequestEvent;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.api.worker.JobClient;
import io.camunda.client.annotation.JobWorker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Camunda worker that publishes DocumentSigningRequestEvent to request customer document signing.
 */
@Slf4j
@Component
public class PublishDocumentWorker {

    private final WorkflowEventPublisher publisher;
    private final String topic;

    public PublishDocumentWorker(WorkflowEventPublisher publisher, @Value("${kafka.topics.document-requested}") String topic) {
        this.publisher = publisher;
        this.topic = topic;
    }

    @JobWorker(type = "publish-document", autoComplete = false)
    public void publishDocument(JobClient client, ActivatedJob job) {
        Map<String, Object> vars = job.getVariablesAsMap();
        String applicationId = String.valueOf(vars.getOrDefault("applicationId", ""));
        String documentId = String.valueOf(vars.getOrDefault("documentId",
                WorkflowEventPublisher.jobReference("DOC", applicationId, job.getKey())));

        DocumentSigningRequestEvent event = new DocumentSigningRequestEvent(applicationId, documentId, java.time.Instant.now());
        publisher.publish(topic, applicationId, event);
        log.info("Published workflow event for topic={} applicationId={}", topic, applicationId);

        client.newCompleteCommand(job.getKey())
                .variables(Map.of("documentPublished", true, "documentId", documentId))
                .send()
                .join();
    }
}
