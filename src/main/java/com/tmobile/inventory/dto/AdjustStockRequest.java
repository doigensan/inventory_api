package com.tmobile.inventory.dto;

import com.tmobile.inventory.domain.AdjustmentReason;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdjustStockRequest(
        @NotNull Integer delta,
        @NotNull AdjustmentReason reason,
        @Size(max = 500) String note
) {
}
