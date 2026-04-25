package com.brain.cortex.base.caching.storage.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

@Configuration
@ConditionalOnProperty(value = "application.s3.enabled", havingValue = "true")
public class S3InitializerConfig {
  @Bean
  public S3Client amazonS3() {
    return S3Client.builder()
        .credentialsProvider(DefaultCredentialsProvider.builder().build())
        .region(Region.AP_SOUTH_1)
        .build();
  }
}
