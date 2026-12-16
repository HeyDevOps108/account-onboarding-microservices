package com.northbridge.onboarding.workers;

import com.northbridge.common.events.OfferReadyEvent;
import com.northbridge.onboarding.account.Account;
import com.northbridge.onboarding.account.AccountRepository;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.api.worker.JobClient;
import io.camunda.client.exception.BpmnError;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WorkflowWorkerTest {

    @Test
    @SuppressWarnings("unchecked")
    void aFailedKafkaAcknowledgementDoesNotCompleteTheCamundaJob() {
        KafkaTemplate<String, Object> kafka = mock(KafkaTemplate.class);
        when(kafka.send(eq("test.offers"), eq("A1"), any(OfferReadyEvent.class)))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker detail")));
        var worker = new PublishOfferWorker(new WorkflowEventPublisher(kafka), "test.offers");
        var client = mock(JobClient.class);
        var job = mock(ActivatedJob.class);
        when(job.getVariablesAsMap()).thenReturn(Map.of("applicationId", "A1", "customerId", "C1",
                "eligibilityResult", Map.of("offeredLimit", 50000)));
        var failure = assertThrows(IllegalStateException.class, () -> worker.publishOffer(client, job));
        assertFalse(failure.getMessage().contains("broker detail"));
        verify(kafka).send(eq("test.offers"), eq("A1"), any(OfferReadyEvent.class));
        verifyNoInteractions(client);
    }

    @Test
    void redeliveryRetainsTheSameReference() {
        String first = WorkflowEventPublisher.jobReference("OFFER", "A1", 123);
        assertTrue(first.startsWith("OFFER-"));
        assertEquals(first, WorkflowEventPublisher.jobReference("OFFER", "A1", 123));
        assertNotEquals(first, WorkflowEventPublisher.jobReference("OFFER", "A1", 124));
        assertNotEquals(first, WorkflowEventPublisher.jobReference("DOC", "A1", 123));
    }

    @Test
    void repeatedActivationReusesTheCommittedAccountForTheSameCustomerOnly() {
        var repository = mock(AccountRepository.class);
        var worker = new ActivateAccountWorker(repository);
        var account = new Account();
        account.setApplicationId("A1");
        account.setCustomerId("C1");
        account.setAccountId("ACCT-1");
        account.setStatus("ACTIVE");
        when(repository.findByApplicationId("A1")).thenReturn(Optional.of(account));

        var job = mock(ActivatedJob.class);
        when(job.getKey()).thenReturn(77L);
        when(job.getVariablesAsMap()).thenReturn(Map.of("applicationId", "A1", "customerId", "C1"));
        var client = mock(JobClient.class, RETURNS_DEEP_STUBS);
        worker.activateAccount(client, job);
        verify(client.newCompleteCommand(77L)).variables(Map.of("accountActivated", true, "accountId", "ACCT-1"));

        var otherClient = mock(JobClient.class);
        when(job.getVariablesAsMap()).thenReturn(Map.of("applicationId", "A1", "customerId", "C2"));
        assertThrows(BpmnError.class, () -> worker.activateAccount(otherClient, job));
        verifyNoInteractions(otherClient);
        verify(repository, never()).save(any(Account.class));
    }
}
