package com.northbridge.onboarding.workers;

import com.northbridge.common.events.OfferReadyEvent;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.api.worker.JobClient;
import io.camunda.client.annotation.JobWorker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.HashMap;

/**
 * Camunda worker that publishes OfferReadyEvent to Kafka when an offer is produced.
 */
@Slf4j
@Component
public class PublishOfferWorker {

    private final WorkflowEventPublisher publisher;
    private final String topic;

    public PublishOfferWorker(WorkflowEventPublisher publisher, @Value("${kafka.topics.offer-ready}") String topic) {
        this.publisher = publisher;
        this.topic = topic;
    }

    @JobWorker(type = "publish-offer", autoComplete = false)
    public void publishOffer(JobClient client, ActivatedJob job) {
        Map<String, Object> vars = job.getVariablesAsMap();
        String applicationId = String.valueOf(vars.getOrDefault("applicationId", ""));
        String offerId = WorkflowEventPublisher.jobReference("OFFER", applicationId, job.getKey());
        // Read offeredLimit from process variables (DMN should compute this). Do not hardcode a test default here.
        BigDecimal offeredLimit = null;

        Object limitObj = vars.get("offeredLimit");
        if (limitObj == null) {
            // Fallback: DMN result may be returned as eligibilityResult object containing offeredLimit
            Object eligibilityObj = vars.get("eligibilityResult");
            if (eligibilityObj instanceof Map) {
                Object nested = ((Map<?, ?>) eligibilityObj).get("offeredLimit");
                if (nested != null) limitObj = nested;
            } else if (eligibilityObj instanceof String) {
                try {
                    tools.jackson.databind.ObjectMapper mapper = new tools.jackson.databind.ObjectMapper();
                    Map<?, ?> parsed = mapper.readValue(String.valueOf(eligibilityObj), Map.class);
                    if (parsed.get("offeredLimit") != null) limitObj = parsed.get("offeredLimit");
                } catch (Exception ex) {
                    log.debug("Invalid eligibility result for applicationId={}", applicationId);
                }
            }
        }

        if (limitObj != null) {
            try {
                offeredLimit = new BigDecimal(String.valueOf(limitObj));
            } catch (Exception ex) {
                log.warn("Invalid offeredLimit for applicationId={}", applicationId);
            }
        } else {
            log.warn("No offeredLimit process variable present for applicationId={}; downstream consumers may receive a null limit", applicationId);
        }

        String customerId = String.valueOf(vars.getOrDefault("customerId", null));
        if ("null".equals(customerId)) customerId = null;
        OfferReadyEvent event = new OfferReadyEvent(applicationId, offerId, customerId, offeredLimit, java.time.Instant.now());
        publisher.publish(topic, applicationId, event);
        log.info("Published workflow event for topic={} applicationId={}", topic, applicationId);

        // Build completion variables in a null-safe way (Map.of does not accept null values)
        Map<String, Object> completionVars = new HashMap<>();
        completionVars.put("offerPublished", true);
        completionVars.put("offerId", offerId);
        if (offeredLimit != null) {
            completionVars.put("offeredLimit", offeredLimit.doubleValue());
        }

        client.newCompleteCommand(job.getKey())
                .variables(completionVars)
                .send()
                .join();
    }
}
