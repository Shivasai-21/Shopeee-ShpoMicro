package com.shop.product;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

import org.springframework.stereotype.Component;

@Component
public class ProductMetrics {

    private final MeterRegistry registry;

    private final Counter productListRequests;
    private final Counter productsCreated;

    private final Counter productLookupsFound;
    private final Counter productLookupsNotFound;

    private final Counter stockReservationsSuccessful;
    private final Counter stockReservationsFailed;

    private final Counter stockReleasesSuccessful;
    private final Counter stockReleasesFailed;

    private final Timer productListTimer;

    public ProductMetrics(MeterRegistry registry) {

        this.registry = registry;

        productListRequests = Counter.builder(
                "shopmicro.products.list.requests")
                .description("Total product catalogue requests")
                .register(registry);

        productsCreated = Counter.builder(
                "shopmicro.products.created")
                .description("Total products created")
                .register(registry);

        productLookupsFound = Counter.builder(
                "shopmicro.products.lookup")
                .tag("result", "found")
                .description("Successful product lookups")
                .register(registry);

        productLookupsNotFound = Counter.builder(
                "shopmicro.products.lookup")
                .tag("result", "not_found")
                .description("Unsuccessful product lookups")
                .register(registry);

        stockReservationsSuccessful = Counter.builder(
                "shopmicro.products.stock.reservations")
                .tag("result", "success")
                .description("Successful stock reservations")
                .register(registry);

        stockReservationsFailed = Counter.builder(
                "shopmicro.products.stock.reservations")
                .tag("result", "failure")
                .description("Failed stock reservations")
                .register(registry);

        stockReleasesSuccessful = Counter.builder(
                "shopmicro.products.stock.releases")
                .tag("result", "success")
                .description("Successful stock releases")
                .register(registry);

        stockReleasesFailed = Counter.builder(
                "shopmicro.products.stock.releases")
                .tag("result", "failure")
                .description("Failed stock releases")
                .register(registry);

        productListTimer = Timer.builder(
                "shopmicro.products.list.duration")
                .description("Product catalogue response duration")
                .publishPercentileHistogram()
                .register(registry);
    }

    public void recordListRequest() {
        productListRequests.increment();
    }

    public Timer.Sample startListTimer() {
        return Timer.start(registry);
    }

    public void stopListTimer(Timer.Sample sample) {
        sample.stop(productListTimer);
    }

    public void recordProductCreated() {
        productsCreated.increment();
    }

    public void recordProductLookup(boolean found) {
        if (found) {
            productLookupsFound.increment();
        } else {
            productLookupsNotFound.increment();
        }
    }

    public void recordStockReservation(boolean successful) {
        if (successful) {
            stockReservationsSuccessful.increment();
        } else {
            stockReservationsFailed.increment();
        }
    }

    public void recordStockRelease(boolean successful) {
        if (successful) {
            stockReleasesSuccessful.increment();
        } else {
            stockReleasesFailed.increment();
        }
    }
}
