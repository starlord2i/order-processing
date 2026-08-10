package com.example.orderprocessing.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.test.EmbeddedKafkaZKBroker;
import org.springframework.kafka.test.EmbeddedKafkaBroker;

/**
 * In-process Kafka broker for machines without Docker / virtualization.
 * Activate with: {@code --spring.profiles.active=embedded}
 */
@Configuration
@Profile("embedded")
public class EmbeddedKafkaConfig {

    private static final Logger log = LoggerFactory.getLogger(EmbeddedKafkaConfig.class);

    @Bean(destroyMethod = "destroy")
    public EmbeddedKafkaBroker embeddedKafkaBroker(
            @Value("${app.kafka.topics.order-events}") String orderEventsTopic,
            @Value("${app.kafka.topics.order-events-dlq}") String orderEventsDlqTopic) {

        log.info(
                "Starting embedded Kafka on localhost:9092 (topics: {}, {})",
                orderEventsTopic,
                orderEventsDlqTopic);

        EmbeddedKafkaBroker broker = new EmbeddedKafkaZKBroker(1, true, 2, orderEventsTopic, orderEventsDlqTopic)
                .kafkaPorts(9092)
                .brokerProperty("auto.create.topics.enable", "true");

        return broker;
    }
}
