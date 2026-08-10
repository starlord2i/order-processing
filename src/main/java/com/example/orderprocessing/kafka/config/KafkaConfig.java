package com.example.orderprocessing.kafka.config;

import com.example.orderprocessing.config.KafkaTopicProperties;
import com.example.orderprocessing.domain.event.OrderEvent;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.kafka.ConcurrentKafkaListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/**
 * Kafka infrastructure: topic provisioning and consumer error handling with DLQ routing.
 */
@Configuration
public class KafkaConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaConfig.class);

    private final KafkaTopicProperties topicProperties;

    public KafkaConfig(KafkaTopicProperties topicProperties) {
        this.topicProperties = topicProperties;
    }

    @Bean
    public NewTopic orderEventsTopic() {
        log.info("Provisioning Kafka topic '{}'", topicProperties.getOrderEvents());
        return new NewTopic(topicProperties.getOrderEvents(), 3, (short) 1);
    }

    @Bean
    public NewTopic orderEventsDlqTopic() {
        log.info("Provisioning Kafka DLQ topic '{}'", topicProperties.getOrderEventsDlq());
        return new NewTopic(topicProperties.getOrderEventsDlq(), 3, (short) 1);
    }

    /**
     * Routes permanently failed consumer records to the dead-letter topic.
     * After retries with a fixed backoff, the record is published to
     * {@code order-events.DLQ} and the original offset is committed.
     */
    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, OrderEvent> kafkaTemplate) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate,
                (record, ex) -> {
                    log.error(
                            "Routing failed record to DLQ: topic={}, partition={}, offset={}, key={}, reason={}",
                            record.topic(),
                            record.partition(),
                            record.offset(),
                            record.key(),
                            ex.getMessage(),
                            ex);
                    return new TopicPartition(topicProperties.getOrderEventsDlq(), record.partition());
                });

        // 2 retries (3 total attempts) with 1s backoff before DLQ
        DefaultErrorHandler errorHandler = new DefaultErrorHandler(recoverer, new FixedBackOff(1000L, 2L));
        errorHandler.addNotRetryableExceptions(IllegalArgumentException.class);

        log.info(
                "Configured Kafka DefaultErrorHandler with DLQ='{}' (2 retries, 1s backoff)",
                topicProperties.getOrderEventsDlq());
        return errorHandler;
    }

    /**
     * Listener container factory wired with the DLQ-aware error handler.
     */
    @Bean
    public ConcurrentKafkaListenerContainerFactory<Object, Object> kafkaListenerContainerFactory(
            ConcurrentKafkaListenerContainerFactoryConfigurer configurer,
            ConsumerFactory<Object, Object> consumerFactory,
            DefaultErrorHandler kafkaErrorHandler) {

        ConcurrentKafkaListenerContainerFactory<Object, Object> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        configurer.configure(factory, consumerFactory);
        factory.setCommonErrorHandler(kafkaErrorHandler);
        log.info("Configured kafkaListenerContainerFactory with DLQ error handler");
        return factory;
    }
}
