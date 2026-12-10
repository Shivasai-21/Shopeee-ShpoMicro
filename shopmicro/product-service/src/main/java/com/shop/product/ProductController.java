package com.shop.product;

import java.math.BigDecimal;
import java.util.List;

import io.micrometer.core.instrument.Timer;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    record PageResponse<T>(
            List<T> content,
            long totalElements,
            int totalPages,
            int page
    ) {}

    record CategoryDto(String name, long count) {}

    record StockRequest(int quantity) {}

    private final ProductRepository repo;
    private final ProductMetrics metrics;

    public ProductController(
            ProductRepository repo,
            ProductMetrics metrics) {

        this.repo = repo;
        this.metrics = metrics;
    }

    // =====================================================
    // LIST PRODUCTS
    // =====================================================

    @GetMapping
    public PageResponse<Product> list(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(defaultValue = "featured") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {

        metrics.recordListRequest();

        Timer.Sample sample = metrics.startListTimer();

        try {

            Sort s = switch (sort) {
                case "price_asc" -> Sort.by("price").ascending();
                case "price_desc" -> Sort.by("price").descending();
                case "name" -> Sort.by("name").ascending();
                case "newest" -> Sort.by("id").descending();
                default -> Sort.by("id").ascending();
            };

            size = Math.max(1, Math.min(size, 60));

            Page<Product> result = repo.search(
                    blankToNull(category),
                    blankToNull(q),
                    minPrice,
                    maxPrice,
                    PageRequest.of(Math.max(page, 0), size, s)
            );

            return new PageResponse<>(
                    result.getContent(),
                    result.getTotalElements(),
                    result.getTotalPages(),
                    result.getNumber()
            );

        } finally {
            metrics.stopListTimer(sample);
        }
    }

    // =====================================================
    // PRODUCT CATEGORIES
    // =====================================================

    @GetMapping("/categories")
    public List<CategoryDto> categories() {

        return repo.categoryCounts()
                .stream()
                .map(r -> new CategoryDto(
                        (String) r[0],
                        ((Number) r[1]).longValue()
                ))
                .toList();
    }

    // =====================================================
    // PRODUCT LOOKUP
    // =====================================================

    @GetMapping("/{id}")
    public ResponseEntity<Product> one(@PathVariable Long id) {

        return repo.findById(id)
                .map(product -> {
                    metrics.recordProductLookup(true);
                    return ResponseEntity.ok(product);
                })
                .orElseGet(() -> {
                    metrics.recordProductLookup(false);
                    return ResponseEntity.notFound().build();
                });
    }

    // =====================================================
    // CREATE PRODUCT
    // =====================================================

    @PostMapping
    public Product create(@RequestBody Product p) {

        p.setId(null);

        Product saved = repo.save(p);

        metrics.recordProductCreated();

        return saved;
    }

    // =====================================================
    // RESERVE STOCK
    // =====================================================

    @PostMapping("/{id}/reserve")
    public ResponseEntity<Void> reserve(
            @PathVariable Long id,
            @RequestBody StockRequest r) {

        if (r.quantity() < 1) {

            metrics.recordStockReservation(false);

            return ResponseEntity.badRequest().build();
        }

        if (!repo.existsById(id)) {

            metrics.recordStockReservation(false);

            return ResponseEntity.notFound().build();
        }

        if (repo.reserve(id, r.quantity()) == 0) {

            metrics.recordStockReservation(false);

            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }

        metrics.recordStockReservation(true);

        return ResponseEntity.ok().build();
    }

    // =====================================================
    // RELEASE STOCK
    // =====================================================

    @PostMapping("/{id}/release")
    public ResponseEntity<Void> release(
            @PathVariable Long id,
            @RequestBody StockRequest r) {

        if (r.quantity() < 1) {

            metrics.recordStockRelease(false);

            return ResponseEntity.badRequest().build();
        }

        if (repo.release(id, r.quantity()) == 0) {

            metrics.recordStockRelease(false);

            return ResponseEntity.notFound().build();
        }

        metrics.recordStockRelease(true);

        return ResponseEntity.ok().build();
    }

    // =====================================================
    // UTILITY
    // =====================================================

    private static String blankToNull(String s) {

        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
