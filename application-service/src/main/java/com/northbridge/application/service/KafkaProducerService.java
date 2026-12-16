package com.northbridge.application.service;

import com.northbridge.application.model.ApplicationEvent;
import com.northbridge.common.events.ApplicationSubmittedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.support.SendResult;
import java.util.concurrent.CompletableFuture;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.Instant;
import tools.jackson.databind.ObjectMapper;

/**
 * Kafka Producer Service
 * Sends application events to the 'application.submitted' Kafka topic using the common ApplicationSubmittedEvent shape.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KafkaProducerService {

    private final KafkaTemplate<String, com.northbridge.common.events.ApplicationSubmittedEvent> kafkaTemplate;

    @Value("${kafka.topics.application-submitted}")
    private String topic;

    /**
     * Send an application event to Kafka
     */
    public void sendApplicationEvent(ApplicationEvent event) {
        if (event.getTimestamp() == null) {
            event.setTimestamp(LocalDateTime.now());
        }

        // Map internal ApplicationEvent to common ApplicationSubmittedEvent
        ApplicationSubmittedEvent common = new ApplicationSubmittedEvent();
        common.setApplicationId(event.getApplicationId());
        // forward customerId if present, otherwise generate a test customerId so downstream consumers get a non-null value
        common.setCustomerId(event.getCustomerId() != null ? event.getCustomerId() : (event.getApplicationId() != null ? "CUST-" + event.getApplicationId() : null));
        common.setProductType("CURRENT_ACCOUNT");
        common.setCreatedAt(Instant.now());
        // include applicant details so consumers can validate immediately
        common.setApplicantName(event.getApplicantName());
        common.setEmail(event.getEmail());
        // If payload is provided, serialize it into payloadRef so downstream consumers can access it without Mongo.
        if (event.getPayload() != null) {
            try {
                ObjectMapper mapper = new ObjectMapper();
                String payloadJson = mapper.writeValueAsString(event.getPayload());
                common.setPayloadRef(payloadJson);
            } catch (Exception ex) {
                log.warn("Unable to serialize application payload ({})", ex.getClass().getSimpleName());
                common.setPayloadRef(null);
            }
        } else {
            common.setPayloadRef(null);
        }

        CompletableFuture<SendResult<String, ApplicationSubmittedEvent>> future =
                kafkaTemplate.send(topic, event.getApplicationId(), common);
        future.whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Kafka publish failed for topic={} error={}", topic, ex.getClass().getSimpleName());
            } else if (result != null && result.getRecordMetadata() != null) {
                log.info("Application event sent successfully with ID: {}. Partition: {}, Offset: {}",
                        event.getApplicationId(),
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset());
            } else {
                log.info("Application event send completed for ID: {} (no metadata)", event.getApplicationId());
            }
        });
    }

    /**
     * Send a simple test message
     */
    public void sendTestMessage(String applicationId, String applicantName) {
        ApplicationEvent event = new ApplicationEvent();
        event.setApplicationId(applicationId);
        event.setApplicantName(applicantName);
        event.setEmail(applicantName.toLowerCase().replace(" ", ".") + "@example.com");
        // set a test customerId so local tests have a non-null customerId
        event.setCustomerId("CUST-" + applicationId);
        event.setStatus("SUBMITTED");
        event.setEventType("APPLICATION_SUBMITTED");
        event.setTimestamp(LocalDateTime.now());

        sendApplicationEvent(event);
    }

}
