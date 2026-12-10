package com.shop.order;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class OrderMetrics {

    private final MeterRegistry registry;

    private final Counter ordersCreated;
    private final Counter ordersFailed;

    private final Timer orderCreationTimer;

    public OrderMetrics(MeterRegistry registry) {

        this.registry = registry;

        // Successful order creation counter
        ordersCreated = Counter.builder("shopmicro.orders.created")
                .description("Total successfully created orders")
                .register(registry);

        // Failed order creation counter
        ordersFailed = Counter.builder("shopmicro.orders.failed")
                .description("Total failed order creation attempts")
                .register(registry);

        // Order processing duration
        orderCreationTimer = Timer.builder(
                        "shopmicro.order.creation.duration")
                .description("Time taken to create an order")
                .publishPercentileHistogram()
                .serviceLevelObjectives(
                        Duration.ofMillis(250),
                        Duration.ofMillis(500),
                        Duration.ofSeconds(1),
                        Duration.ofSeconds(2)
                )
                .register(registry);
    }

    public Timer.Sample startCreation() {
        return Timer.start(registry);
    }

    public void recordCreated() {
        ordersCreated.increment();
    }

    public void recordFailed() {
        ordersFailed.increment();
    }

    public void stopCreation(Timer.Sample sample) {
        sample.stop(orderCreationTimer);
    }
}
