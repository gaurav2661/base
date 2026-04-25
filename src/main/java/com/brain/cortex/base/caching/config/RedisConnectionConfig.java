package com.brain.cortex.base.caching.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.util.Objects;

@Configuration
@Slf4j
@ConditionalOnProperty(value = "application.redis.enabled", havingValue = "true")
public class RedisConnectionConfig {
  @Value(value = "${spring.data.redis.host}")
  private String redisHost;

  @Value(value = "${spring.data.redis.port}")
  private int redisPort;

  @Value(value = "${spring.data.redis.password}")
  private String redisPassword;

  @Value(value = "${spring.data.redis.username}")
  private String userName;

  @Bean
  public LettuceConnectionFactory lettuceConnectionFactory() {
    RedisStandaloneConfiguration standaloneConfiguration = new RedisStandaloneConfiguration();
    standaloneConfiguration.setHostName(redisHost);
    standaloneConfiguration.setPort(redisPort);
    standaloneConfiguration.setUsername(userName);
    standaloneConfiguration.setPassword(redisPassword);
    return new LettuceConnectionFactory(standaloneConfiguration);
  }

  @Bean
  public HashOperations<String, String, String> hashOperations() {
    RedisTemplate<String, String> redisTemplate = new RedisTemplate<>();
    try {
      boolean redisConnection =
          Objects.equals(lettuceConnectionFactory().getConnection().ping(), "PONG");
      if (redisConnection) {
        log.info("successfully connected to redis server");
        redisTemplate.setConnectionFactory(lettuceConnectionFactory());
        redisTemplate.setKeySerializer(new StringRedisSerializer());
        redisTemplate.setHashKeySerializer(new StringRedisSerializer());
        redisTemplate.setValueSerializer(new StringRedisSerializer());
        // redisTemplate.setEnableTransactionSupport(true); //Note: enabling transaction support can
        // have performance implications
        redisTemplate.afterPropertiesSet();
      } else {
        throw new RuntimeException("failed to connect redis server...");
      }
    } catch (RuntimeException e) {
      log.error("exception occurred " + e.getMessage());
      e.printStackTrace();
    }
    return redisTemplate.opsForHash();
  }
}
