package com.colabspace;

import com.colabspace.common.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class ColabSpaceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ColabSpaceApplication.class, args);
    }
}
