package com.northbridge.onboarding.workers;

import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.api.worker.JobClient;
import io.camunda.client.annotation.JobWorker;
import io.camunda.client.exception.BpmnError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

import com.northbridge.onboarding.account.Account;
import com.northbridge.onboarding.account.AccountRepository;

/**
 * Camunda worker that provisions and persists account records during activation.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ActivateAccountWorker {

    private final AccountRepository accountRepository;

    @JobWorker(type = "activate-account", autoComplete = false)
    public void activateAccount(JobClient client, ActivatedJob job) {
        Map<String, Object> vars = job.getVariablesAsMap();
        String applicationId = String.valueOf(vars.getOrDefault("applicationId", ""));
        String accountId = String.valueOf(vars.getOrDefault("accountId", "ACCT-" + java.util.UUID.randomUUID()));

        if (applicationId.isBlank()) {
            throw new BpmnError("ACTIVATION_FAILED", "Activation rejected: missing applicationId");
        }

        String customerId = String.valueOf(vars.getOrDefault("customerId", ""));
        // Camunda may redeliver a job after a committed insert but before completion.
        var existing = accountRepository.findByApplicationId(applicationId);
        if (existing.isPresent()) {
            completeExisting(client, job, existing.get(), customerId);
            return;
        }

        // Persist account record
        BigDecimal offeredLimit = null;
        Object offeredObj = vars.get("offeredLimit");
        try {
            if (offeredObj != null) {
                offeredLimit = new BigDecimal(String.valueOf(offeredObj));
            }
        } catch (Exception ex) {
            log.warn("Invalid offeredLimit for applicationId={}", applicationId);
        }

        Account account = new Account();
        account.setApplicationId(applicationId);
        account.setAccountId(accountId);
        account.setCustomerId(customerId);
        account.setOfferedLimit(offeredLimit);
        account.setStatus("ACTIVATED");
        account.setActivatedAt(Instant.now());

        try {
            accountRepository.save(account);
            log.info("Persisted account for applicationId={}", applicationId);
        } catch (org.springframework.dao.DataIntegrityViolationException conflict) {
            // A concurrent worker may have won the unique application_id insert.
            Account saved = accountRepository.findByApplicationId(applicationId)
                    .orElseThrow(() -> new BpmnError("ACTIVATION_FAILED", "Account persistence conflict"));
            completeExisting(client, job, saved, customerId);
            return;
        } catch (Exception ex) {
            log.error("Account persistence failed for applicationId={} error={}", applicationId, ex.getClass().getSimpleName());
            throw new BpmnError("ACTIVATION_FAILED", "Failed to persist account");
        }

        complete(client, job, accountId);
    }

    private void completeExisting(JobClient client, ActivatedJob job, Account saved, String customerId) {
        if (customerId.isBlank() || !customerId.equals(saved.getCustomerId())
                || !("ACTIVATED".equals(saved.getStatus()) || "ACTIVE".equals(saved.getStatus()))) {
            throw new BpmnError("ACTIVATION_FAILED", "Conflicting account for application");
        }
        complete(client, job, saved.getAccountId());
    }

    private void complete(JobClient client, ActivatedJob job, String accountId) {
        client.newCompleteCommand(job.getKey())
                .variables(Map.of("accountActivated", true, "accountId", accountId))
                .send()
                .join();
    }
}
