package com.northbridge.application.config;

import com.northbridge.common.config.KafkaClientSettings;
import com.northbridge.common.config.WslKafkaEnvironmentPostProcessor;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.mock.env.MockEnvironment;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class KafkaConfigTest {

    @Test
    void bothProducerFactoriesAndConsumerReceiveTheSameSecuritySettings() {
        var env = new MockEnvironment()
                .withProperty("spring.kafka.bootstrap-servers", "broker.example.test:19092")
                .withProperty("spring.kafka.consumer.group-id", "applications-test")
                .withProperty("spring.kafka.security.protocol", "SASL_SSL");
        env.getPropertySources().addFirst(new SystemEnvironmentPropertySource("variables", Map.of(
                "KAFKA_SASL_MECHANISM", "SCRAM-SHA-512",
                "KAFKA_SASL_JAAS_CONFIG", UUID.randomUUID().toString(),
                "KAFKA_SSL_TRUSTSTORE_LOCATION", "truststore.p12",
                "KAFKA_SSL_TRUSTSTORE_TYPE", "PKCS12")));
        var config = new KafkaConfig(env);
        var json = JsonMapper.builder().build();
        var consumer = config.consumerFactory().getConfigurationProperties();
        var submitted = config.producerFactory(json).getConfigurationProperties();
        var events = config.objectProducerFactory(json).getConfigurationProperties();
        for (var properties : List.of(submitted, events, consumer)) {
            assertEquals("broker.example.test:19092", properties.get("bootstrap.servers"));
            assertEquals("SASL_SSL", properties.get("security.protocol"));
            assertEquals("SCRAM-SHA-512", properties.get("sasl.mechanism"));
            assertTrue(properties.containsKey("sasl.jaas.config"));
            assertEquals("truststore.p12", properties.get("ssl.truststore.location"));
            assertEquals("PKCS12", properties.get("ssl.truststore.type"));
            assertFalse(properties.containsKey("ssl.endpoint.identification.algorithm"));
        }
        assertEquals("applications-test", consumer.get("group.id"));
        assertEquals("earliest", consumer.get("auto.offset.reset"));
        assertEquals("all", submitted.get("acks"));
        assertEquals(3, events.get("retries"));
    }

    @Test
    void incompleteSettingsDoNotFallBackToAnInsecureBroker() {
        var env = new MockEnvironment();
        assertThrows(IllegalStateException.class, () -> KafkaClientSettings.connectionProperties(env));
        env.setProperty("spring.kafka.bootstrap-servers", "broker.example.test:19092");
        env.setProperty("spring.kafka.security.protocol", "SASL_SSL");
        assertThrows(IllegalStateException.class, () -> KafkaClientSettings.connectionProperties(env));
        env.setProperty("kafka.sasl.mechanism", "PLAIN");
        assertThrows(IllegalStateException.class, () -> KafkaClientSettings.connectionProperties(env));
        env.setProperty("spring.kafka.security.protocol", "invalid");
        assertThrows(IllegalStateException.class, () -> KafkaClientSettings.connectionProperties(env));
    }

    @Test
    void aConfiguredBrokerWinsOverWslDetection() {
        var env = new MockEnvironment().withProperty("KAFKA_BOOTSTRAP_SERVERS", "localhost:19092");
        env.setActiveProfiles("local", "wsl");
        new WslKafkaEnvironmentPostProcessor().postProcessEnvironment(env, null);
        assertEquals("localhost:19092", env.getProperty("KAFKA_BOOTSTRAP_SERVERS"));
        assertFalse(env.getPropertySources().contains("wsl-kafka"));
    }
}
