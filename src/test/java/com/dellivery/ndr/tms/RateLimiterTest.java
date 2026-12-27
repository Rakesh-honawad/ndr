package com.dellivery.ndr.tms;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RateLimiterTest {
    @Test
    void countsCallsAndFreesThemAfterTheWindow() throws InterruptedException {
        var limiter = new RateLimiter(2, 200);
        limiter.acquire();
        limiter.acquire();
        assertEquals(0, limiter.spare());
        long start = System.nanoTime();
        limiter.acquire(); // has to wait for the window
        assertTrue((System.nanoTime() - start) / 1_000_000 >= 150);
    }
}
