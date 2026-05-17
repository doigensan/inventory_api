package com.tmobile.inventory.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "inventory.retry")
public record RetryProperties(int maxAttempts, long initialDelayMs, double multiplier, long maxDelayMs) {
}
