package com.pharma.shipment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ShipmentAuditApplication {

    public static void main(String[] args) {
        SpringApplication.run(ShipmentAuditApplication.class, args);
    }
}