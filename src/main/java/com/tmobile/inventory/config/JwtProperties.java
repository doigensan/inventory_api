package com.tmobile.inventory.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "inventory.jwt")
public record JwtProperties(String issuer, String secret, Duration expiration) {
}
