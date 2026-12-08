package com.example.voucher;

import java.time.Clock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class VoucherApplication {

    public static void main(String[] args) {
        SpringApplication.run(VoucherApplication.class, args);
    }

    /** One clock for the whole app, so tests can replace it with a fixed one. */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
