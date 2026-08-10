package com.example.paymentinventory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class PaymentInventoryApplication {

    private static final Logger log = LoggerFactory.getLogger(PaymentInventoryApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(PaymentInventoryApplication.class, args);
        log.info("Payment Inventory service started");
    }
}
