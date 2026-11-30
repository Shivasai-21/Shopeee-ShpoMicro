package com.shop.order;

import java.util.List;

public record CheckoutRequest(String customerName, String email, String phone, String address,
                              String city, String pincode, String paymentMethod, List<Item> items) {
    public record Item(Long productId, int quantity) {}
}
