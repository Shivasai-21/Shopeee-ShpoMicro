package com.shop.order;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OrderService {

    record ProductDto(Long id, String name, BigDecimal price, Integer stock, String imageUrl) {}
    record StockRequest(int quantity) {}

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private static final BigDecimal FREE_SHIPPING_ABOVE = new BigDecimal("999");
    private static final BigDecimal SHIPPING_FEE = new BigDecimal("49");

    private final OrderRepository repo;
    private final RestClient products;

    public OrderService(OrderRepository repo,
                        @Value("${product.service.url}") String productUrl,
                        RestClient.Builder builder) {
        this.repo = repo;
        this.products = builder.baseUrl(productUrl).build();
    }

    public Order place(CheckoutRequest req) {
        validate(req);

        // merge duplicate product lines
        Map<Long, Integer> wanted = new LinkedHashMap<>();
        for (CheckoutRequest.Item it : req.items()) {
            wanted.merge(it.productId(), it.quantity(), Integer::sum);
        }

        List<OrderItem> items = new ArrayList<>();
        try {
            for (Map.Entry<Long, Integer> e : wanted.entrySet()) {
                ProductDto p = fetch(e.getKey());
                reserve(p, e.getValue());
                OrderItem oi = new OrderItem();
                oi.setProductId(p.id());
                oi.setProductName(p.name());
                oi.setImageUrl(p.imageUrl());
                oi.setUnitPrice(p.price());
                oi.setQuantity(e.getValue());
                oi.setLineTotal(p.price().multiply(BigDecimal.valueOf(e.getValue())));
                items.add(oi);
            }
        } catch (RuntimeException ex) {
            items.forEach(this::release);   // compensate: give reserved stock back
            throw ex;
        }

        BigDecimal subtotal = items.stream().map(OrderItem::getLineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal shipping = subtotal.compareTo(FREE_SHIPPING_ABOVE) >= 0 ? BigDecimal.ZERO : SHIPPING_FEE;

        Order o = new Order();
        o.setCustomerName(req.customerName().trim());
        o.setEmail(req.email().trim().toLowerCase());
        o.setPhone(req.phone().trim());
        o.setAddress(req.address().trim());
        o.setCity(req.city().trim());
        o.setPincode(req.pincode().trim());
        o.setPaymentMethod(req.paymentMethod());
        o.setItems(items);
        o.setSubtotal(subtotal);
        o.setShipping(shipping);
        o.setTotal(subtotal.add(shipping));
        o.setStatus("CONFIRMED");
        o.setCreatedAt(LocalDateTime.now());
        try {
            return repo.save(o);
        } catch (RuntimeException ex) {
            items.forEach(this::release);
            throw ex;
        }
    }

    private void validate(CheckoutRequest r) {
        if (r.items() == null || r.items().isEmpty()) bad("Cart is empty");
        if (blank(r.customerName()) || blank(r.address()) || blank(r.city())) bad("Name and address are required");
        if (blank(r.email()) || !r.email().contains("@")) bad("A valid email is required");
        if (blank(r.phone()) || !r.phone().trim().matches("\\d{10}")) bad("Phone must be 10 digits");
        if (blank(r.pincode()) || !r.pincode().trim().matches("\\d{6}")) bad("Pincode must be 6 digits");
        if (blank(r.paymentMethod())) bad("Choose a payment method");
        for (CheckoutRequest.Item it : r.items()) {
            if (it.productId() == null || it.quantity() < 1 || it.quantity() > 20) bad("Invalid item quantity");
        }
    }

    private ProductDto fetch(Long id) {
        try {
            ProductDto p = products.get().uri("/api/products/{id}", id).retrieve().body(ProductDto.class);
            if (p == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found");
            return p;
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product " + id + " not found");
        }
    }

    private void reserve(ProductDto p, int qty) {
        try {
            products.post().uri("/api/products/{id}/reserve", p.id())
                    .contentType(MediaType.APPLICATION_JSON).body(new StockRequest(qty))
                    .retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.Conflict e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Not enough stock for " + p.name());
        }
    }

    private void release(OrderItem it) {
        try {
            products.post().uri("/api/products/{id}/release", it.getProductId())
                    .contentType(MediaType.APPLICATION_JSON).body(new StockRequest(it.getQuantity()))
                    .retrieve().toBodilessEntity();
        } catch (RuntimeException e) {
            log.error("Failed to release stock for product {}", it.getProductId(), e);
        }
    }

    private static boolean blank(String s) { return s == null || s.isBlank(); }
    private static void bad(String m) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, m); }
}
