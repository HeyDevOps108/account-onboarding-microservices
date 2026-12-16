package com.northbridge.onboarding.config;

import com.northbridge.common.config.ServiceEndpoint;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

import java.util.Locale;

/** Check the selected connection before the remote client or job workers start. */
@Configuration(proxyBeanMethods = false)
public class CamundaConnectionGuard {

    @Bean
    static BeanFactoryPostProcessor camundaConnectionCheck(Environment environment) {
        return factory -> validate(environment);
    }

    static void validate(Environment env) {
        String mode = required(env, "mode");
        String method = required(env, "auth.method").toLowerCase(Locale.ROOT);
        if (env.acceptsProfiles(Profiles.of("saas"))) {
            if (!"saas".equalsIgnoreCase(mode) || !"oidc".equals(method)) {
                throw new IllegalStateException("The saas profile requires Camunda SaaS with OIDC");
            }
            required(env, "cloud.cluster-id");
            required(env, "cloud.region");
            required(env, "auth.client-id");
            required(env, "auth.client-secret");
            return;
        }
        if (!"selfmanaged".equalsIgnoreCase(mode.replace("-", ""))) {
            throw new IllegalStateException("Activate the saas profile for Camunda SaaS");
        }
        ServiceEndpoint.http("CAMUNDA_GRPC_ADDRESS", required(env, "grpc-address"));
        ServiceEndpoint.http("CAMUNDA_REST_ADDRESS", required(env, "rest-address"));
        switch (method) {
            case "basic" -> {
                required(env, "auth.username");
                required(env, "auth.password");
            }
            case "oidc" -> {
                required(env, "auth.client-id");
                required(env, "auth.client-secret");
                ServiceEndpoint.http("CAMUNDA_TOKEN_URL", required(env, "auth.token-url"));
                required(env, "auth.audience");
            }
            case "none" -> { /* Only for an engine configured without client authentication. */ }
            default -> throw new IllegalStateException("CAMUNDA_AUTH_METHOD must be basic, oidc or none");
        }
    }

    private static String required(Environment env, String suffix) {
        String key = "camunda.client." + suffix;
        String value = env.getProperty(key);
        if (value == null || value.isBlank() || value.startsWith("<") || value.startsWith("${")) {
            throw new IllegalStateException("Missing required Camunda property " + key);
        }
        return value;
    }
}
