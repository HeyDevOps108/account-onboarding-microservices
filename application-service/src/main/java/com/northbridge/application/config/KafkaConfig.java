package com.northbridge.application.config;

import com.northbridge.common.config.KafkaClientSettings;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;

import java.time.Duration;
import java.util.Map;

/**
 * Kafka Configuration
 * Uses Spring Kafka JacksonJsonSerializer/JacksonJsonDeserializer and application-common event type.
 */
@Configuration
@EnableKafka
@RequiredArgsConstructor
@Slf4j
public class KafkaConfig {

    private final Environment environment;

    @Value("${spring.lifecycle.timeout-per-shutdown-phase}")
    private Duration shutdownTimeout;

    @Bean
    public ProducerFactory<String, com.northbridge.common.events.ApplicationSubmittedEvent> producerFactory(tools.jackson.databind.json.JsonMapper mapper) {
        Map<String, Object> configProps = KafkaClientSettings.connectionProperties(environment);
        configProps.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        // VALUE_SERIALIZER_CLASS_CONFIG left for informational parity but we construct serializer with a mapper below
        configProps.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JacksonJsonSerializer.class);
        configProps.put(ProducerConfig.ACKS_CONFIG, "all");
        configProps.put(ProducerConfig.RETRIES_CONFIG, 3);
        configProps.put(ProducerConfig.LINGER_MS_CONFIG, 100);
        configProps.put(ProducerConfig.BATCH_SIZE_CONFIG, 16384);

        return new DefaultKafkaProducerFactory<>(configProps, new org.apache.kafka.common.serialization.StringSerializer(), new JacksonJsonSerializer<com.northbridge.common.events.ApplicationSubmittedEvent>(mapper));
    }

    @Bean
    public KafkaTemplate<String, com.northbridge.common.events.ApplicationSubmittedEvent> kafkaTemplate(ProducerFactory<String, com.northbridge.common.events.ApplicationSubmittedEvent> producerFactory) {
        return new KafkaTemplate<>(producerFactory);
    }

    @Bean
    public ProducerFactory<String, Object> objectProducerFactory(tools.jackson.databind.json.JsonMapper mapper) {
        Map<String, Object> configProps = KafkaClientSettings.connectionProperties(environment);
        configProps.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        configProps.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JacksonJsonSerializer.class);
        configProps.put(ProducerConfig.ACKS_CONFIG, "all");
        configProps.put(ProducerConfig.RETRIES_CONFIG, 3);
        configProps.put(ProducerConfig.LINGER_MS_CONFIG, 100);
        configProps.put(ProducerConfig.BATCH_SIZE_CONFIG, 16384);

        return new DefaultKafkaProducerFactory<>(configProps, new org.apache.kafka.common.serialization.StringSerializer(), new JacksonJsonSerializer<Object>(mapper));
    }

    @Bean
    public KafkaTemplate<String, Object> kafkaObjectTemplate(ProducerFactory<String, Object> objectProducerFactory) {
        return new KafkaTemplate<>(objectProducerFactory);
    }

    @Bean
    public ConsumerFactory<String, String> consumerFactory() {
        Map<String, Object> props = KafkaClientSettings.connectionProperties(environment);
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, KafkaClientSettings.consumerGroup(environment));
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");

        return new DefaultKafkaConsumerFactory<>(props, new StringDeserializer(), new StringDeserializer());
    }

    @Bean(name = "kafkaListenerContainerFactory")
    public ConcurrentKafkaListenerContainerFactory<String, String> kafkaListenerContainerFactory() {
        ConcurrentKafkaListenerContainerFactory<String, String> factory = new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory());
        factory.getContainerProperties().setShutdownTimeout(shutdownTimeout.toMillis());
        factory.getContainerProperties().setPollTimeout(3000);
        // DefaultErrorHandler: retry twice with 1s backoff then skip-and-log the record to avoid consumer stall on bad messages
        org.springframework.kafka.listener.DefaultErrorHandler errorHandler = new org.springframework.kafka.listener.DefaultErrorHandler(
                (record, ex) -> log.error("Kafka record skipped after retries. topic={} partition={} offset={} error={}",
                        record.topic(), record.partition(), record.offset(), ex.getClass().getSimpleName()),
                new org.springframework.util.backoff.FixedBackOff(1000L, 2)
        );
        factory.setCommonErrorHandler(errorHandler);
        return factory;
    }

}
