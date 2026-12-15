package com.animeartshop.config;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/** Simple per-IP limit for forms people could abuse (admin login, find my order). */
public class RateLimiter {
    private record Window(int count, long resetAt) {}

    private final int max;
    private final long windowMs;
    private final ConcurrentHashMap<String, Window> hits = new ConcurrentHashMap<>();

    public RateLimiter(int max, Duration window) {
        this.max = max;
        this.windowMs = window.toMillis();
    }

    /** Counts one attempt and returns true if this IP is still under the limit. */
    public boolean tryAcquire(String key) {
        long now = System.currentTimeMillis();
        if (hits.size() > 5000) hits.entrySet().removeIf(e -> e.getValue().resetAt() < now);
        Window w = hits.compute(key, (k, old) ->
            old == null || old.resetAt() < now ? new Window(1, now + windowMs) : new Window(old.count() + 1, old.resetAt()));
        return w.count() <= max;
    }

    public void reset(String key) { hits.remove(key); }
}
