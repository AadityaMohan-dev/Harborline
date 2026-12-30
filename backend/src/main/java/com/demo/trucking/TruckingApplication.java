package com.demo.trucking;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class TruckingApplication {
    public static void main(String[] args) {
        SpringApplication.run(TruckingApplication.class, args);
    }
}
