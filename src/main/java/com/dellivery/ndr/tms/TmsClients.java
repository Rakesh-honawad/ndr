package com.dellivery.ndr.tms;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/** One client, and so one rate limit, per API key. */
public final class TmsClients {
    private static final ConcurrentHashMap<String, TmsClient> CACHE = new ConcurrentHashMap<>();
    private TmsClients() {}

    public static TmsClient of(String url, String key) {
        return CACHE.computeIfAbsent(key, k ->
                new TmsClient(url, k, new RateLimiter(30, 60_000), Duration.ofSeconds(10), 500));
    }
}
