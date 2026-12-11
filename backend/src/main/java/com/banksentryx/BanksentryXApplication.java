package com.banksentryx;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class BanksentryXApplication {
    public static void main(String[] args) {
        SpringApplication.run(BanksentryXApplication.class, args);
    }
}
