package com.omrix.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;

import java.net.InetAddress;
import java.net.UnknownHostException;

@Configuration
public class RedisConfig {

    @Bean
    public LettuceConnectionFactory redisConnectionFactory() throws UnknownHostException {
        // "redis" naam ko Java ke apne (working) resolver se IP mein convert karo,
        // taaki Lettuce ko seedha IP mile aur usko DNS lookup karna hi na pade.
        String redisIp = InetAddress.getByName("redis").getHostAddress();

        RedisStandaloneConfiguration config = new RedisStandaloneConfiguration();
        config.setHostName(redisIp);
        config.setPort(6379);

        return new LettuceConnectionFactory(config);
    }
}