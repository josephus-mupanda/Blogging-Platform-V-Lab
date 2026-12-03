package com.example.Blogging_Platform_V.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Lab 5: the caches, with Caffeine. Each cache has two limits, so the memory stays small:
 * - maximumSize: when a cache is full, Caffeine removes the entries that are used the least.
 * - expireAfterWrite: an entry is removed this long after it was stored, so a stale value cannot live for ever.
 *
 * The size of each cache is chosen from the data, not at random. For example "posts" holds one entry per post,
 * so it must be at least as big as the number of posts that are read often. If it is smaller, most reads
 * miss the cache and go to the database (we saw this in the measurements: with 1,000 entries and 5,000 posts
 * read at random, reading a post was slower than before).
 */
@Configuration
public class CacheConfig {

    @Bean
    CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager();
        manager.registerCustomCache("posts", cache(10_000, Duration.ofMinutes(10)));   // one post per entry
        manager.registerCustomCache("users", cache(1_000, Duration.ofMinutes(10)));    // one user per entry
        manager.registerCustomCache("tags", cache(100, Duration.ofMinutes(10)));       // the list of tags
        // A page of posts or a search result. Each entry holds up to 10 posts, so fewer entries are kept.
        // The posts change often, so these entries live only one minute.
        manager.registerCustomCache("feeds", cache(500, Duration.ofSeconds(60)));
        // The dashboard counts: one entry. They may be 10 seconds old, which is fine for an overview.
        manager.registerCustomCache("dashboard", cache(1, Duration.ofSeconds(10)));
        return manager;
    }

    private Cache<Object, Object> cache(long maximumSize, Duration expireAfterWrite) {
        return Caffeine.newBuilder().maximumSize(maximumSize).expireAfterWrite(expireAfterWrite).build();
    }
}
