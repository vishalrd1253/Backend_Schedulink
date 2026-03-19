package com.schedulink;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SchedulinkApplication {
    public static void main(String[] args) {
        SpringApplication.run(SchedulinkApplication.class, args);
    }
}
