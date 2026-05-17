package com.tmobile.inventory.dto;

import com.tmobile.inventory.domain.DeviceType;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ProductResponse(
        UUID id,
        String sku,
        String name,
        String brand,
        String model,
        DeviceType deviceType,
        String color,
        Integer storageGb,
        BigDecimal price,
        Integer quantityAvailable,
        Integer reorderThreshold,
        Boolean lowStock,
        Boolean active,
        Long version,
        Instant createdAt,
        Instant updatedAt
) implements Serializable {
}
