package com.example.orderservice.kafka;

import com.example.orderservice.config.KafkaTopicProperties;
import org.apache.kafka.clients.admin.NewTopic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OrderKafkaTopicsConfig {

    private static final Logger log = LoggerFactory.getLogger(OrderKafkaTopicsConfig.class);

    @Bean
    public NewTopic orderEventsTopic(KafkaTopicProperties props) {
        log.info("Provisioning topic '{}'", props.getOrderEvents());
        return new NewTopic(props.getOrderEvents(), 3, (short) 1);
    }

    @Bean
    public NewTopic orderEventsDlqTopic(KafkaTopicProperties props) {
        log.info("Provisioning DLQ topic '{}'", props.getOrderEventsDlq());
        return new NewTopic(props.getOrderEventsDlq(), 3, (short) 1);
    }
}
