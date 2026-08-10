package com.example.orderprocessor.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.kafka.topics")
public class KafkaTopicProperties {

    private String orderEvents = "order-events";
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
