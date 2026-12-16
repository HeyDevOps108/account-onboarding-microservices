package com.northbridge.application.config;

import com.northbridge.application.auth.AuthClient;
import com.northbridge.common.config.ServiceEndpoint;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

class HttpClientConfigTest {

    @Test
    void rejectsInvalidEndpointsAndUnboundedTimeouts() {
        assertThrows(IllegalStateException.class, () -> ServiceEndpoint.http("AUTH_SERVICE_URL", "/relative"));
        assertThrows(IllegalStateException.class, () -> ServiceEndpoint.http("AUTH_SERVICE_URL", "https://user@service.test"));
        assertThrows(IllegalStateException.class, () -> new RestTemplateConfig().restTemplate(0, 1000));
        assertThrows(IllegalStateException.class, () -> new RestTemplateConfig().restTemplate(1000, 0));
    }

    @Test
    void upstreamRejectionUsesTheExistingInvalidTokenPath() {
        var http = new RestTemplateConfig().restTemplate(500, 1000);
        var server = MockRestServiceServer.bindTo(http).build();
        var client = new AuthClient(http, "https://identity.example.test/gateway/");
        server.expect(requestTo("https://identity.example.test/gateway/api/auth/validate"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));
        assertThrows(IllegalArgumentException.class, () -> client.validateAndGetSubject("Bearer invalid"));
        server.verify();
    }

    @Test
    void dependencyFailuresDoNotExposeTheUpstreamMessage() {
        var response = new DownstreamExceptionHandler().handle(new ResourceAccessException("internal detail"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertEquals("Dependent service unavailable", response.getBody());
    }
}
