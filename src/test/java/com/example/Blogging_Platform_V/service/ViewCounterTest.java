package com.example.Blogging_Platform_V.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

/**
 * Lab 5, thread safety. 50 threads read the same posts at the same moment.
 * The ViewCounter must not lose a single read. A plain HashMap is shown next to it for comparison.
 */
class ViewCounterTest {
    private static final int THREADS = 50;
    private static final int READS_PER_THREAD = 2_000;
    private static final long[] POSTS = {1, 2, 3};

    @Test
    void noReadIsLostWhenManyThreadsCountAtTheSameTime() throws Exception {
        ViewCounter counter = new ViewCounter();

        runInParallel(() -> {
            for (int i = 0; i < READS_PER_THREAD; i++) {
                counter.record(POSTS[i % POSTS.length]);
            }
        });

        long total = 0;
        for (long post : POSTS) {
            total += counter.get(post);
        }
        long expected = (long) THREADS * READS_PER_THREAD;
        System.out.println("ViewCounter counted " + total + " of " + expected + " reads (lost " + (expected - total) + ")");
        assertThat(total).isEqualTo(expected);
    }

    @Test
    void aPlainHashMapDoesNotGiveThatGuarantee() throws Exception {
        Map<Long, Long> unsafe = new HashMap<>();
        for (long post : POSTS) {
            unsafe.put(post, 0L);   // the keys exist, so the map itself is not changed while the threads run
        }

        runInParallel(() -> {
            for (int i = 0; i < READS_PER_THREAD; i++) {
                long post = POSTS[i % POSTS.length];
                unsafe.put(post, unsafe.get(post) + 1);   // read, add, write: two threads can read the same value
            }
        });

        long total = unsafe.values().stream().mapToLong(Long::longValue).sum();
        long expected = (long) THREADS * READS_PER_THREAD;
        System.out.println("HashMap counted " + total + " of " + expected + " reads (lost " + (expected - total) + ")");
        // Usually less than expected. It is never more, and the exact number changes from run to run.
        assertThat(total).isLessThanOrEqualTo(expected);
    }

    private void runInParallel(Runnable work) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch go = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(THREADS);
        for (int t = 0; t < THREADS; t++) {
            pool.submit(() -> {
                ready.countDown();
                try {
                    go.await();          // all threads start together, to make the clash likely
                    work.run();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }
        ready.await();
        go.countDown();
        done.await();
        pool.shutdown();
    }
}
