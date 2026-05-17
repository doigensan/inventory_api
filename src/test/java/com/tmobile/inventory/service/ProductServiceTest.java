package com.tmobile.inventory.service;

import com.tmobile.inventory.domain.AdjustmentReason;
import com.tmobile.inventory.domain.DeviceType;
import com.tmobile.inventory.domain.InventoryAdjustment;
import com.tmobile.inventory.domain.Product;
import com.tmobile.inventory.dto.AdjustStockRequest;
import com.tmobile.inventory.dto.CreateProductRequest;
import com.tmobile.inventory.exception.DuplicateResourceException;
import com.tmobile.inventory.exception.InsufficientStockException;
import com.tmobile.inventory.exception.ResourceNotFoundException;
import com.tmobile.inventory.mapper.ProductMapper;
import com.tmobile.inventory.repository.InventoryAdjustmentRepository;
import com.tmobile.inventory.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock ProductRepository productRepository;
    @Mock InventoryAdjustmentRepository adjustmentRepository;

    ProductService service;

    @BeforeEach
    void setUp() {
        service = new ProductService(productRepository, adjustmentRepository, new ProductMapper());
    }

    @Test
    void createProduct_rejectsDuplicateSku() {
        var request = sampleCreate("APL-IPH17-256-BLK");
        when(productRepository.existsBySkuIgnoreCase("APL-IPH17-256-BLK")).thenReturn(true);

        assertThatThrownBy(() -> service.createProduct(request))
            .isInstanceOf(DuplicateResourceException.class)
            .hasMessageContaining("APL-IPH17-256-BLK");

        verify(productRepository, never()).save(any());
    }

    @Test
    void createProduct_persistsAndReturnsResponse() {
        var request = sampleCreate("APL-IPH17-256-BLK");
        when(productRepository.existsBySkuIgnoreCase("APL-IPH17-256-BLK")).thenReturn(false);
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> withId(inv.<Product>getArgument(0)));

        var response = service.createProduct(request);

        assertThat(response.sku()).isEqualTo("APL-IPH17-256-BLK");
        assertThat(response.quantityAvailable()).isEqualTo(25);
        assertThat(response.lowStock()).isFalse();
    }

    @Test
    void adjustStock_negativeDeltaBelowZero_throws() {
        var product = sampleProduct(2);
        when(productRepository.findById(product.getId())).thenReturn(Optional.of(product));

        var request = new AdjustStockRequest(-5, AdjustmentReason.SALE, "oversold");
        assertThatThrownBy(() -> service.adjustStock(product.getId(), request, "staff"))
            .isInstanceOf(InsufficientStockException.class);

        verify(adjustmentRepository, never()).save(any());
    }

    @Test
    void adjustStock_validDelta_persistsAdjustment() {
        var product = sampleProduct(10);
        when(productRepository.findById(product.getId())).thenReturn(Optional.of(product));
        when(adjustmentRepository.save(any(InventoryAdjustment.class)))
            .thenAnswer(inv -> withId(inv.<InventoryAdjustment>getArgument(0)));

        var response = service.adjustStock(product.getId(),
            new AdjustStockRequest(-3, AdjustmentReason.SALE, "POS-1"), "staff");

        assertThat(response.delta()).isEqualTo(-3);
        assertThat(response.actor()).isEqualTo("staff");
        assertThat(product.getQuantityAvailable()).isEqualTo(7);
    }

    @Test
    void getProduct_missing_throwsResourceNotFound() {
        var missing = UUID.randomUUID();
        when(productRepository.findById(missing)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getProduct(missing))
            .isInstanceOf(ResourceNotFoundException.class);
    }

    private CreateProductRequest sampleCreate(String sku) {
        return new CreateProductRequest(sku, "iPhone 17", "Apple", "iPhone 17",
            DeviceType.PHONE, "Black", 256, new BigDecimal("999.99"), 25, 5);
    }

    private Product sampleProduct(int quantity) {
        return Product.builder()
            .id(UUID.randomUUID())
            .sku("APL-IPH17-256-BLK")
            .name("iPhone 17")
            .brand("Apple")
            .model("iPhone 17")
            .deviceType(DeviceType.PHONE)
            .color("Black")
            .storageGb(256)
            .price(new BigDecimal("999.99"))
            .quantityAvailable(quantity)
            .reorderThreshold(5)
            .active(true)
            .version(0L)
            .createdAt(Instant.now())
            .updatedAt(Instant.now())
            .build();
    }

    private Product withId(Product p) {
        return p.toBuilder()
            .id(p.getId() != null ? p.getId() : UUID.randomUUID())
            .createdAt(Instant.now())
            .updatedAt(Instant.now())
            .version(0L)
            .build();
    }

    private InventoryAdjustment withId(InventoryAdjustment a) {
        return InventoryAdjustment.builder()
            .id(UUID.randomUUID())
            .product(a.getProduct())
            .delta(a.getDelta())
            .reason(a.getReason())
            .note(a.getNote())
            .actor(a.getActor())
            .createdAt(Instant.now())
            .build();
    }
}
