package com.northbridge.onboarding.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CamundaConnectionGuardTest {

    private MockEnvironment selfManaged() {
        return new MockEnvironment()
                .withProperty("camunda.client.mode", "self-managed")
                .withProperty("camunda.client.grpc-address", "https://jobs.example.test:26500")
                .withProperty("camunda.client.rest-address", "https://processes.example.test");
    }

    @Test
    void requiresBothEndpointsAndExplicitAuthenticationMethod() {
        var env = selfManaged();
        assertThrows(IllegalStateException.class, () -> CamundaConnectionGuard.validate(env));
        env.setProperty("camunda.client.auth.method", "none");
        assertDoesNotThrow(() -> CamundaConnectionGuard.validate(env));
        env.setProperty("camunda.client.rest-address", "");
        assertThrows(IllegalStateException.class, () -> CamundaConnectionGuard.validate(env));
    }

    @Test
    void validatesTheSelectedMethodInsteadOfFallingBackToSdkCredentials() {
        var env = selfManaged().withProperty("camunda.client.auth.method", "basic");
        assertThrows(IllegalStateException.class, () -> CamundaConnectionGuard.validate(env));
        env.setProperty("camunda.client.auth.username", "test");
        env.setProperty("camunda.client.auth.password", UUID.randomUUID().toString());
        assertDoesNotThrow(() -> CamundaConnectionGuard.validate(env));
        env.setProperty("camunda.client.auth.method", "oidc");
        env.setProperty("camunda.client.auth.client-id", "test-client");
        env.setProperty("camunda.client.auth.client-secret", UUID.randomUUID().toString());
        assertThrows(IllegalStateException.class, () -> CamundaConnectionGuard.validate(env));
        env.setProperty("camunda.client.auth.token-url", "https://identity.example.test/token");
        env.setProperty("camunda.client.auth.audience", "test-audience");
        assertDoesNotThrow(() -> CamundaConnectionGuard.validate(env));
    }

    @Test
    void saasUsesClusterAndRegionInsteadOfLocalGatewayAddresses() {
        var env = new MockEnvironment()
                .withProperty("camunda.client.mode", "saas")
                .withProperty("camunda.client.auth.method", "oidc")
                .withProperty("camunda.client.auth.client-id", "client")
                .withProperty("camunda.client.auth.client-secret", UUID.randomUUID().toString())
                .withProperty("camunda.client.cloud.cluster-id", "test-cluster");
        env.setActiveProfiles("saas");
        assertThrows(IllegalStateException.class, () -> CamundaConnectionGuard.validate(env));
        env.setProperty("camunda.client.cloud.region", "test-region");
        assertDoesNotThrow(() -> CamundaConnectionGuard.validate(env));
    }
}
