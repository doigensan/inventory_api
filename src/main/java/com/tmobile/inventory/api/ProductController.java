package com.tmobile.inventory.api;

import com.tmobile.inventory.dto.AdjustStockRequest;
import com.tmobile.inventory.dto.CreateProductRequest;
import com.tmobile.inventory.dto.InventoryAdjustmentResponse;
import com.tmobile.inventory.dto.PageResponse;
import com.tmobile.inventory.dto.ProductResponse;
import com.tmobile.inventory.dto.UpdateProductRequest;
import com.tmobile.inventory.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.security.Principal;
import java.util.Set;
import java.util.UUID;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/products")
@Tag(name = "Products")
public class ProductController {

    private final ProductService productService;

    private static final Set<String> ALLOWED_SORT_PROPERTIES = Set.of(
        "sku", "name", "brand", "model", "deviceType", "color",
        "storageGb", "price", "quantityAvailable", "reorderThreshold",
        "createdAt", "updatedAt"
    );

    @GetMapping
    @Operation(summary = "List products (paged)")
    @PreAuthorize("hasAnyRole('VIEWER','STAFF','MANAGER','ADMIN')")
    public PageResponse<ProductResponse> listProducts(
            @RequestParam(defaultValue = "true") boolean active,
            @ParameterObject @PageableDefault(size = 20, sort = "sku") Pageable pageable
    ) {
        return productService.listProducts(active, sanitizeSort(pageable));
    }

    private static Pageable sanitizeSort(Pageable pageable) {
        var safeOrders = pageable.getSort().stream()
            .filter(order -> ALLOWED_SORT_PROPERTIES.contains(order.getProperty()))
            .toList();
        var safeSort = safeOrders.isEmpty() ? Sort.by("sku") : Sort.by(safeOrders);
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), safeSort);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a product by id")
    @PreAuthorize("hasAnyRole('VIEWER','STAFF','MANAGER','ADMIN')")
    public ProductResponse getProduct(@PathVariable UUID id) {
        return productService.getProduct(id);
    }

    @PostMapping
    @Operation(summary = "Create a new product")
    @PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
    public ResponseEntity<ProductResponse> createProduct(@Valid @RequestBody CreateProductRequest request) {
        var response = productService.createProduct(request);
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(response.id())
            .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update product attributes")
    @PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
    public ProductResponse updateProduct(@PathVariable UUID id, @Valid @RequestBody UpdateProductRequest request) {
        return productService.updateProduct(id, request);
    }

    @PatchMapping("/{id}/stock")
    @Operation(summary = "Adjust on-hand stock (sale/return/restock/etc)")
    @PreAuthorize("hasAnyRole('STAFF','MANAGER','ADMIN')")
    public InventoryAdjustmentResponse adjustStock(
            @PathVariable UUID id,
            @Valid @RequestBody AdjustStockRequest request,
            Principal principal
    ) {
        return productService.adjustStock(id, request, principal.getName());
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Deactivate a product (soft delete)")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteProduct(@PathVariable UUID id) {
        productService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }
}
