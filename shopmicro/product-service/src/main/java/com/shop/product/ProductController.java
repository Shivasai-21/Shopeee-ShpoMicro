package com.shop.product;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    record PageResponse<T>(List<T> content, long totalElements, int totalPages, int page) {}
    record CategoryDto(String name, long count) {}
    record StockRequest(int quantity) {}

    private final ProductRepository repo;

    public ProductController(ProductRepository repo) {
        this.repo = repo;
    }

    @GetMapping
    public PageResponse<Product> list(@RequestParam(required = false) String category,
                                      @RequestParam(required = false) String q,
                                      @RequestParam(required = false) BigDecimal minPrice,
                                      @RequestParam(required = false) BigDecimal maxPrice,
                                      @RequestParam(defaultValue = "featured") String sort,
                                      @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "12") int size) {
        Sort s = switch (sort) {
            case "price_asc" -> Sort.by("price").ascending();
            case "price_desc" -> Sort.by("price").descending();
            case "name" -> Sort.by("name").ascending();
            case "newest" -> Sort.by("id").descending();
            default -> Sort.by("id").ascending();
        };
        size = Math.max(1, Math.min(size, 60));
        Page<Product> result = repo.search(blankToNull(category), blankToNull(q), minPrice, maxPrice,
                PageRequest.of(Math.max(page, 0), size, s));
        return new PageResponse<>(result.getContent(), result.getTotalElements(), result.getTotalPages(), result.getNumber());
    }

    @GetMapping("/categories")
    public List<CategoryDto> categories() {
        return repo.categoryCounts().stream()
                .map(r -> new CategoryDto((String) r[0], ((Number) r[1]).longValue()))
                .toList();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Product> one(@PathVariable Long id) {
        return repo.findById(id).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public Product create(@RequestBody Product p) {
        p.setId(null);
        return repo.save(p);
    }

    /** Called by order-service when an order is placed. 409 if not enough stock. */
    @PostMapping("/{id}/reserve")
    public ResponseEntity<Void> reserve(@PathVariable Long id, @RequestBody StockRequest r) {
        if (r.quantity() < 1) return ResponseEntity.badRequest().build();
        if (!repo.existsById(id)) return ResponseEntity.notFound().build();
        if (repo.reserve(id, r.quantity()) == 0) return ResponseEntity.status(HttpStatus.CONFLICT).build();
        return ResponseEntity.ok().build();
    }

    /** Compensation: put stock back if a later step of the order fails. */
    @PostMapping("/{id}/release")
    public ResponseEntity<Void> release(@PathVariable Long id, @RequestBody StockRequest r) {
        if (r.quantity() < 1) return ResponseEntity.badRequest().build();
        return repo.release(id, r.quantity()) == 0 ? ResponseEntity.notFound().build() : ResponseEntity.ok().build();
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
