package com.dellivery.ndr.tms;

import java.util.ArrayDeque;
import java.util.concurrent.locks.ReentrantLock;

/** Sliding window: at most `limit` calls in any `windowMs`. Use one per API key. */
public class RateLimiter {
    private final int limit;
    private final long windowMs;
    private final ArrayDeque<Long> calls = new ArrayDeque<>();
    private final ReentrantLock lock = new ReentrantLock();

    public RateLimiter(int limit, long windowMs) {
        this.limit = limit;
        this.windowMs = windowMs;
    }

    /** Calls still free in the current window. */
    public int spare() {
        lock.lock();
        try {
            long now = System.nanoTime() / 1_000_000;
            while (!calls.isEmpty() && now - calls.peekFirst() >= windowMs) calls.pollFirst();
            return limit - calls.size();
        } finally {
            lock.unlock();
        }
    }

    public void acquire() throws InterruptedException {
        while (true) {
            long wait;
            lock.lock();
            try {
                long now = System.nanoTime() / 1_000_000;
                while (!calls.isEmpty() && now - calls.peekFirst() >= windowMs) calls.pollFirst();
                if (calls.size() < limit) {
                    calls.addLast(now);
                    return;
                }
                wait = windowMs - (now - calls.peekFirst());
            } finally {
                lock.unlock();
            }
            Thread.sleep(Math.max(wait, 1)); // never sleep while holding the lock
        }
    }
}
