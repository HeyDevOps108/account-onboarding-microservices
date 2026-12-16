package com.northbridge.onboarding.workers;

import com.northbridge.common.events.AccountActivatedEvent;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.api.worker.JobClient;
import io.camunda.client.annotation.JobWorker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Camunda worker that publishes AccountActivatedEvent after account provisioning completes.
 */
@Slf4j
@Component
public class PublishActivatedWorker {

    private final WorkflowEventPublisher publisher;
    private final String topic;

    public PublishActivatedWorker(WorkflowEventPublisher publisher, @Value("${kafka.topics.account-activated}") String topic) {
        this.publisher = publisher;
        this.topic = topic;
    }

    @JobWorker(type = "publish-activated", autoComplete = false)
    public void publishActivated(JobClient client, ActivatedJob job) {
        Map<String, Object> vars = job.getVariablesAsMap();
        String applicationId = String.valueOf(vars.getOrDefault("applicationId", ""));
        String accountId = String.valueOf(vars.getOrDefault("accountId", "ACCT-" + java.util.UUID.randomUUID()));

        AccountActivatedEvent event = new AccountActivatedEvent(applicationId, accountId, java.time.Instant.now());
        publisher.publish(topic, applicationId, event);
        log.info("Published workflow event for topic={} applicationId={}", topic, applicationId);

        client.newCompleteCommand(job.getKey())
                .variables(Map.of("accountPublished", true, "accountId", accountId))
                .send()
                .join();
    }
}
