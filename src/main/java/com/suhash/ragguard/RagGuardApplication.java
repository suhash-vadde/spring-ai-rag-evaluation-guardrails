package com.suhash.ragguard;

import com.suhash.ragguard.config.RagProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(RagProperties.class)
public class RagGuardApplication {

    public static void main(String[] args) {
        SpringApplication.run(RagGuardApplication.class, args);
    }
}
