package com.example.Blogging_Platform_V.service;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import org.springframework.stereotype.Component;

/**
 * Lab 5: how many times each post was read since the application started.
 *
 * Many request threads call record() at the same time, so the map must be thread safe:
 * - ConcurrentHashMap: several threads can add and read keys at the same time without corrupting the map.
 * - computeIfAbsent: creates the counter of a post once, even if two threads arrive together.
 * - LongAdder: increment() is safe without a lock, and faster than a synchronized long when many threads count.
 * A plain HashMap with "put(key, get(key) + 1)" would lose some increments (see ViewCounterTest).
 */
@Component
public class ViewCounter {
    private final ConcurrentHashMap<Long, LongAdder> views = new ConcurrentHashMap<>();

    public void record(long postId) {
        views.computeIfAbsent(postId, id -> new LongAdder()).increment();
    }

    public long get(long postId) {
        LongAdder counter = views.get(postId);
        return counter == null ? 0 : counter.sum();
    }
}
