package com.example.Blogging_Platform_V.config;

import java.util.concurrent.ThreadPoolExecutor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Lab 5: the thread pool for the asynchronous work.
 * - @EnableAsync turns on @Async, @EnableScheduling turns on @Scheduled.
 * - The pool starts with core-size threads. When all of them are busy, tasks wait in the queue.
 *   Only when the queue is full (queue-capacity) the pool adds threads, up to max-size.
 * - When everything is full, CallerRunsPolicy makes the calling thread run the task itself.
 *   That slows the caller down instead of losing the task or throwing an error.
 */
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncConfig {

    @Bean("analyticsExecutor")
    ThreadPoolTaskExecutor analyticsExecutor(@Value("${app.async.core-size}") int coreSize,
                                             @Value("${app.async.max-size}") int maxSize,
                                             @Value("${app.async.queue-capacity}") int queueCapacity) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(coreSize);
        executor.setMaxPoolSize(maxSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix("analytics-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        return executor;
    }
}
