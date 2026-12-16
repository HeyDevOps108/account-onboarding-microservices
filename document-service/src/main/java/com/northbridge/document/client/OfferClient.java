package com.northbridge.document.client;

import com.northbridge.common.config.ServiceEndpoint;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Client to query application-service for the owner/customerId of an application.
 */
@Component
public class OfferClient {

    private final RestTemplate restTemplate;

    private final String applicationServiceUrl;

    public OfferClient(RestTemplate restTemplate, @Value("${application.service.url}") String applicationServiceUrl) {
        this.restTemplate = restTemplate;
        this.applicationServiceUrl = ServiceEndpoint.http("APPLICATION_SERVICE_URL", applicationServiceUrl);
    }

    public String getCustomerIdForApplication(String applicationId, String authorization) {
        HttpHeaders headers = new HttpHeaders();
        if (authorization != null && !authorization.isBlank()) {
            // Ensure Authorization header uses Bearer prefix if caller sent raw token
            String value = authorization.trim();
            if (!value.toLowerCase().startsWith("bearer ")) {
                value = "Bearer " + value;
            }
            headers.set(HttpHeaders.AUTHORIZATION, value);
        }

        HttpEntity<Void> req = new HttpEntity<>(headers);
        ResponseEntity<Map> resp = restTemplate.exchange(applicationServiceUrl + "/api/offers/{applicationId}",
                HttpMethod.GET, req, Map.class, applicationId);
        if (!resp.getStatusCode().is2xxSuccessful() || resp.getBody() == null) return null;
        Object cid = resp.getBody().get("customerId");
        return cid == null ? null : String.valueOf(cid);
    }
}
