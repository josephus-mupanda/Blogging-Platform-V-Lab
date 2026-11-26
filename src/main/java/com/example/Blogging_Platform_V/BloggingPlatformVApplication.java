package com.example.Blogging_Platform_V;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

/** @EnableCaching turns on Spring Cache, so @Cacheable, @CachePut and @CacheEvict work in the services. */
@SpringBootApplication
@EnableCaching
public class BloggingPlatformVApplication {

	public static void main(String[] args) {
		SpringApplication.run(BloggingPlatformVApplication.class, args);
	}

}
