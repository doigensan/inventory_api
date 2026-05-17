package com.tmobile.inventory.dto;

import com.tmobile.inventory.domain.DeviceType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateProductRequest(
        @NotBlank @Size(max = 64) @Pattern(regexp = "^[A-Z0-9-]{3,64}$",
            message = "sku must be uppercase letters, digits and dashes") String sku,
        @NotBlank @Size(max = 160) String name,
        @NotBlank @Size(max = 80) String brand,
        @NotBlank @Size(max = 120) String model,
        @NotNull DeviceType deviceType,
        @NotBlank @Size(max = 64) String color,
        @NotNull @Min(1) Integer storageGb,
        @NotNull @DecimalMin(value = "0.01") BigDecimal price,
        @NotNull @PositiveOrZero Integer quantityAvailable,
        @NotNull @PositiveOrZero Integer reorderThreshold
) {
}
