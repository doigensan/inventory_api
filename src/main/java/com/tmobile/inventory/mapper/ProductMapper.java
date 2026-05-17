package com.tmobile.inventory.mapper;

import com.tmobile.inventory.domain.InventoryAdjustment;
import com.tmobile.inventory.domain.Product;
import com.tmobile.inventory.dto.InventoryAdjustmentResponse;
import com.tmobile.inventory.dto.ProductResponse;
import org.springframework.stereotype.Component;

@Component
public class ProductMapper {

    public ProductResponse toResponse(Product product) {
        return new ProductResponse(
            product.getId(),
            product.getSku(),
            product.getName(),
            product.getBrand(),
            product.getModel(),
            product.getDeviceType(),
            product.getColor(),
            product.getStorageGb(),
            product.getPrice(),
            product.getQuantityAvailable(),
            product.getReorderThreshold(),
            product.isLowStock(),
            product.getActive(),
            product.getVersion(),
            product.getCreatedAt(),
            product.getUpdatedAt()
        );
    }

    public InventoryAdjustmentResponse toResponse(InventoryAdjustment adjustment) {
        return new InventoryAdjustmentResponse(
            adjustment.getId(),
            adjustment.getProduct().getId(),
            adjustment.getDelta(),
            adjustment.getReason(),
            adjustment.getNote(),
            adjustment.getActor(),
            adjustment.getCreatedAt()
        );
    }
}
