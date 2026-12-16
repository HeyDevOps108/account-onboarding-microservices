package com.northbridge.common.config;

import org.springframework.core.env.Environment;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Shared by the manually constructed Kafka producer and consumer factories. */
public final class KafkaClientSettings {

    private static final Set<String> PROTOCOLS = Set.of("PLAINTEXT", "SSL", "SASL_PLAINTEXT", "SASL_SSL");

    private KafkaClientSettings() {}

    public static Map<String, Object> connectionProperties(Environment env) {
        Map<String, Object> settings = new HashMap<>();
        settings.put("bootstrap.servers", required(env, "spring.kafka.bootstrap-servers"));
        String protocol = required(env, "spring.kafka.security.protocol").toUpperCase(Locale.ROOT);
        if (!PROTOCOLS.contains(protocol)) {
            throw new IllegalStateException("Invalid KAFKA_SECURITY_PROTOCOL");
        }
        settings.put("security.protocol", protocol);
        if (protocol.startsWith("SASL_")) {
            settings.put("sasl.mechanism", required(env, "kafka.sasl.mechanism"));
            // Optional for clients using a JVM JAAS configuration file.
            if (!optional(settings, env, "sasl.jaas.config")
                    && env.getProperty("java.security.auth.login.config", "").isBlank()) {
                throw new IllegalStateException("Set KAFKA_SASL_JAAS_CONFIG or configure a JVM JAAS file");
            }
        }
        if (protocol.endsWith("SSL")) {
            // Leave endpoint identification and the default JVM trust roots intact.
            if (optional(settings, env, "ssl.truststore.location")) {
                optional(settings, env, "ssl.truststore.type");
                optional(settings, env, "ssl.truststore.password");
            }
            if (optional(settings, env, "ssl.keystore.location")) {
                optional(settings, env, "ssl.keystore.type");
                settings.put("ssl.keystore.password", required(env, "kafka.ssl.keystore.password"));
                optional(settings, env, "ssl.key.password");
            }
        }
        return settings;
    }

    public static String consumerGroup(Environment env) {
        return required(env, "spring.kafka.consumer.group-id").trim();
    }

    private static boolean optional(Map<String, Object> target, Environment env, String key) {
        String value = env.getProperty("kafka." + key);
        if (value == null || value.isBlank()) return false;
        target.put(key, value);
        return true;
    }

    private static String required(Environment env, String key) {
        String value = env.getProperty(key);
        if (value == null || value.isBlank() || value.startsWith("<") || value.startsWith("${")) {
            throw new IllegalStateException("Missing required Kafka property " + key);
        }
        return value;
    }
}
