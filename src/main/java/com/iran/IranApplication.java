package com.iran;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point. @SpringBootApplication turns on auto-configuration and scans
 * every class under com.iran for @Component, @Service, @RestController, etc.
 */
@SpringBootApplication
public class IranApplication {

    public static void main(String[] args) {
        SpringApplication.run(IranApplication.class, args);
    }
}
