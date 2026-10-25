package com.stanislavsharov.dpp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class DppApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(DppApiApplication.class, args);

    }

}
