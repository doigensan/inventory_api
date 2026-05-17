package com.tmobile.inventory.dto;

import com.tmobile.inventory.domain.AdjustmentReason;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

public record InventoryAdjustmentResponse(
        UUID id,
        UUID productId,
        Integer delta,
        AdjustmentReason reason,
        String note,
        String actor,
        Instant createdAt
) implements Serializable {
}
