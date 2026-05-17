package com.tmobile.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "products")
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 64)
    private String sku;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(nullable = false, length = 80)
    private String brand;

    @Column(nullable = false, length = 120)
    private String model;

    @Enumerated(EnumType.STRING)
    @Column(name = "device_type", nullable = false, length = 32)
    private DeviceType deviceType;

    @Column(nullable = false, length = 64)
    private String color;

    @Column(name = "storage_gb", nullable = false)
    private Integer storageGb;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "quantity_available", nullable = false)
    private Integer quantityAvailable;

    @Column(name = "reorder_threshold", nullable = false)
    private Integer reorderThreshold;

    @Column(nullable = false)
    private Boolean active;

    @Version
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public void updateDetails(String name,
                              String brand,
                              String model,
                              DeviceType deviceType,
                              String color,
                              Integer storageGb,
                              BigDecimal price,
                              Integer reorderThreshold,
                              Boolean active) {
        this.name = name;
        this.brand = brand;
        this.model = model;
        this.deviceType = deviceType;
        this.color = color;
        this.storageGb = storageGb;
        this.price = price;
        this.reorderThreshold = reorderThreshold;
        this.active = active;
    }

    public void deactivate() {
        this.active = false;
    }

    public void adjustStock(int delta) {
        var updated = this.quantityAvailable + delta;
        if (updated < 0) {
            throw new IllegalArgumentException(
                "Stock would drop below zero (current=%d, delta=%d)".formatted(this.quantityAvailable, delta));
        }
        this.quantityAvailable = updated;
    }

    public boolean isLowStock() {
        return this.quantityAvailable <= this.reorderThreshold;
    }

    @PrePersist
    void prePersist() {
        var now = Instant.now();
        if (this.active == null) this.active = true;
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        this.updatedAt = Instant.now();
    }
}
