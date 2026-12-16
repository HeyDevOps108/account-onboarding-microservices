package com.northbridge.application.auth;

import com.northbridge.common.config.ServiceEndpoint;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Component
public class AuthClient {

    private final RestTemplate restTemplate;

    private final String authServiceUrl;

    public AuthClient(RestTemplate restTemplate, @Value("${auth.service.url}") String authServiceUrl) {
        this.restTemplate = restTemplate;
        this.authServiceUrl = ServiceEndpoint.http("AUTH_SERVICE_URL", authServiceUrl);
    }

    public String validateAndGetSubject(String bearerToken) {
        if (bearerToken == null || bearerToken.isBlank()) throw new IllegalArgumentException("Missing Authorization header");
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.AUTHORIZATION, bearerToken);
        HttpEntity<Void> req = new HttpEntity<>(headers);
        ResponseEntity<Map> resp;
        try {
            resp = restTemplate.exchange(authServiceUrl + "/api/auth/validate", HttpMethod.GET, req, Map.class);
        } catch (HttpClientErrorException.Unauthorized | HttpClientErrorException.Forbidden ex) {
            throw new IllegalArgumentException("Invalid token");
        }
        if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null && resp.getBody().get("subject") != null) {
            return String.valueOf(resp.getBody().get("subject"));
        }
        throw new IllegalArgumentException("Invalid token or unable to validate");
    }
}
