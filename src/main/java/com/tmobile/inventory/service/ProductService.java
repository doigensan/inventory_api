package com.tmobile.inventory.service;

import com.tmobile.inventory.domain.InventoryAdjustment;
import com.tmobile.inventory.domain.Product;
import com.tmobile.inventory.dto.AdjustStockRequest;
import com.tmobile.inventory.dto.CreateProductRequest;
import com.tmobile.inventory.dto.InventoryAdjustmentResponse;
import com.tmobile.inventory.dto.PageResponse;
import com.tmobile.inventory.dto.ProductResponse;
import com.tmobile.inventory.dto.UpdateProductRequest;
import com.tmobile.inventory.exception.DuplicateResourceException;
import com.tmobile.inventory.exception.InsufficientStockException;
import com.tmobile.inventory.exception.ResourceNotFoundException;
import com.tmobile.inventory.mapper.ProductMapper;
import com.tmobile.inventory.repository.InventoryAdjustmentRepository;
import com.tmobile.inventory.repository.ProductRepository;
import io.micrometer.core.annotation.Counted;
import io.micrometer.core.annotation.Timed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DeadlockLoserDataAccessException;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.data.domain.Pageable;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService {

    static final String PRODUCTS_PAGE_CACHE = "products-page";
    static final String PRODUCT_CACHE = "product";

    private final ProductRepository productRepository;
    private final InventoryAdjustmentRepository adjustmentRepository;
    private final ProductMapper productMapper;

    @Timed(value = "inventory.products.list", description = "List products")
    @Transactional(readOnly = true)
    @Cacheable(
        value = PRODUCTS_PAGE_CACHE,
        key = "'active=' + #active + ':p=' + #pageable.pageNumber + ':s=' + #pageable.pageSize + ':srt=' + #pageable.sort"
    )
    public PageResponse<ProductResponse> listProducts(boolean active, Pageable pageable) {
        var page = active ? productRepository.findByActiveTrue(pageable) : productRepository.findAll(pageable);
        return PageResponse.of(page, productMapper::toResponse);
    }

    @Timed(value = "inventory.products.get", description = "Get product by id")
    @Transactional(readOnly = true)
    @Cacheable(value = PRODUCT_CACHE, key = "#id")
    public ProductResponse getProduct(UUID id) {
        return productMapper.toResponse(findProduct(id));
    }

    @Counted(value = "inventory.products.created", description = "Products created")
    @Timed(value = "inventory.products.create")
    @Transactional
    @CacheEvict(value = PRODUCTS_PAGE_CACHE, allEntries = true)
    @Retryable(
        retryFor = {
            CannotAcquireLockException.class,
            DeadlockLoserDataAccessException.class,
            TransientDataAccessResourceException.class,
            DataAccessResourceFailureException.class
        },
        maxAttemptsExpression = "${inventory.retry.max-attempts:3}",
        backoff = @Backoff(
            delayExpression = "${inventory.retry.initial-delay-ms:200}",
            multiplierExpression = "${inventory.retry.multiplier:2.0}",
            maxDelayExpression = "${inventory.retry.max-delay-ms:2000}"
        )
    )
    public ProductResponse createProduct(CreateProductRequest request) {
        if (productRepository.existsBySkuIgnoreCase(request.sku())) {
            throw new DuplicateResourceException("SKU already exists: " + request.sku());
        }
        var product = Product.builder()
            .sku(request.sku())
            .name(request.name())
            .brand(request.brand())
            .model(request.model())
            .deviceType(request.deviceType())
            .color(request.color())
            .storageGb(request.storageGb())
            .price(request.price())
            .quantityAvailable(request.quantityAvailable())
            .reorderThreshold(request.reorderThreshold())
            .active(true)
            .build();
        var saved = productRepository.save(product);
        log.info("Created product id={} sku={}", saved.getId(), saved.getSku());
        return productMapper.toResponse(saved);
    }

    @Timed(value = "inventory.products.update")
    @Transactional
    @Caching(evict = {
        @CacheEvict(value = PRODUCT_CACHE, key = "#id"),
        @CacheEvict(value = PRODUCTS_PAGE_CACHE, allEntries = true)
    })
    @Retryable(
        retryFor = {
            CannotAcquireLockException.class,
            DeadlockLoserDataAccessException.class,
            TransientDataAccessResourceException.class
        },
        maxAttemptsExpression = "${inventory.retry.max-attempts:3}",
        backoff = @Backoff(
            delayExpression = "${inventory.retry.initial-delay-ms:200}",
            multiplierExpression = "${inventory.retry.multiplier:2.0}",
            maxDelayExpression = "${inventory.retry.max-delay-ms:2000}"
        )
    )
    public ProductResponse updateProduct(UUID id, UpdateProductRequest request) {
        var product = findProduct(id);
        product.updateDetails(
            request.name(),
            request.brand(),
            request.model(),
            request.deviceType(),
            request.color(),
            request.storageGb(),
            request.price(),
            request.reorderThreshold(),
            request.active()
        );
        log.info("Updated product id={}", id);
        return productMapper.toResponse(product);
    }

    @Counted(value = "inventory.products.adjustments", description = "Stock adjustments")
    @Timed(value = "inventory.products.adjust-stock")
    @Transactional
    @Caching(evict = {
        @CacheEvict(value = PRODUCT_CACHE, key = "#id"),
        @CacheEvict(value = PRODUCTS_PAGE_CACHE, allEntries = true)
    })
    @Retryable(
        retryFor = {
            CannotAcquireLockException.class,
            DeadlockLoserDataAccessException.class,
            TransientDataAccessResourceException.class
        },
        maxAttemptsExpression = "${inventory.retry.max-attempts:3}",
        backoff = @Backoff(
            delayExpression = "${inventory.retry.initial-delay-ms:200}",
            multiplierExpression = "${inventory.retry.multiplier:2.0}",
            maxDelayExpression = "${inventory.retry.max-delay-ms:2000}"
        )
    )
    public InventoryAdjustmentResponse adjustStock(UUID id, AdjustStockRequest request, String actor) {
        var product = findProduct(id);
        try {
            product.adjustStock(request.delta());
        } catch (IllegalArgumentException ex) {
            throw new InsufficientStockException(ex.getMessage());
        }
        var adjustment = InventoryAdjustment.builder()
            .product(product)
            .delta(request.delta())
            .reason(request.reason())
            .note(request.note())
            .actor(actor)
            .build();
        var saved = adjustmentRepository.save(adjustment);
        log.info("Adjusted stock product={} delta={} reason={} actor={} newQty={}",
            product.getId(), request.delta(), request.reason(), actor, product.getQuantityAvailable());
        return productMapper.toResponse(saved);
    }

    @Timed(value = "inventory.products.delete")
    @Transactional
    @Caching(evict = {
        @CacheEvict(value = PRODUCT_CACHE, key = "#id"),
        @CacheEvict(value = PRODUCTS_PAGE_CACHE, allEntries = true)
    })
    public void deleteProduct(UUID id) {
        var product = findProduct(id);
        product.deactivate();
        log.info("Deactivated product id={} sku={}", product.getId(), product.getSku());
    }

    private Product findProduct(UUID id) {
        return productRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
    }
}
