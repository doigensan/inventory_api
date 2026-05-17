package com.tmobile.inventory.repository;

import com.tmobile.inventory.domain.InventoryAdjustment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface InventoryAdjustmentRepository extends JpaRepository<InventoryAdjustment, UUID> {

    Page<InventoryAdjustment> findByProductIdOrderByCreatedAtDesc(UUID productId, Pageable pageable);
}
