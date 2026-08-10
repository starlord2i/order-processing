package com.example.orderprocessing.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Typed configuration for application Kafka topic names.
 */
@ConfigurationProperties(prefix = "app.kafka.topics")
public class KafkaTopicProperties {

    /**
     * Primary topic for order lifecycle events.
     */
    private String orderEvents = "order-events";

    /**
     * Dead-letter queue for failed order-event consumption.
     */
    private String orderEventsDlq = "order-events.DLQ";

    public String getOrderEvents() {
        return orderEvents;
    }

    public void setOrderEvents(String orderEvents) {
        this.orderEvents = orderEvents;
    }

    public String getOrderEventsDlq() {
        return orderEventsDlq;
    }

    public void setOrderEventsDlq(String orderEventsDlq) {
        this.orderEventsDlq = orderEventsDlq;
    }
}
