package com.example.Blogging_Platform_V.service;

import com.example.Blogging_Platform_V.dto.TrendingPost;
import com.example.Blogging_Platform_V.entity.Comment;
import com.example.Blogging_Platform_V.entity.Post;
import com.example.Blogging_Platform_V.repository.CommentRepository;
import com.example.Blogging_Platform_V.repository.PostRepository;
import com.example.Blogging_Platform_V.repository.ReviewRepository;
import com.example.Blogging_Platform_V.repository.TagRepository;
import com.example.Blogging_Platform_V.repository.UserRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class AnalyticsService {
    /** The trending list is calculated for this many posts. A request can ask for fewer. */
    static final int MAX_TRENDING = 50;

    private final UserRepository users;
    private final PostRepository posts;
    private final TagRepository tags;
    private final CommentRepository comments;
    private final ReviewRepository reviews;
    private final Executor executor;
    private final ViewCounter views;

    /**
     * The last calculated trending list. It is replaced as a whole (the list is never changed after it is built),
     * so request threads read it with get() and need no lock while the background thread calls set().
     */
    private final AtomicReference<List<TrendingPost>> trendingSnapshot = new AtomicReference<>();

    public AnalyticsService(UserRepository users, PostRepository posts, TagRepository tags,
                            CommentRepository comments, ReviewRepository reviews,
                            @Qualifier("analyticsExecutor") Executor executor, ViewCounter views) {
        this.users = users;
        this.posts = posts;
        this.tags = tags;
        this.comments = comments;
        this.reviews = reviews;
        this.executor = executor;
        this.views = views;
    }

    /**
     * How many records each repository holds. The five counts do not depend on each other, so they run
     * at the same time on the thread pool (CompletableFuture). The request waits for the slowest one,
     * not for the sum of all five. The result is cached for 10 seconds, so a busy dashboard does not
     * run the five queries again for every request.
     */
    @Cacheable("dashboard")
    public Map<String, Long> dashboard() {
        CompletableFuture<Long> userCount = async(users::count);
        CompletableFuture<Long> postCount = async(posts::count);
        CompletableFuture<Long> tagCount = async(tags::count);
        CompletableFuture<Long> commentCount = async(comments::count);
        CompletableFuture<Long> reviewCount = async(reviews::count);
        CompletableFuture.allOf(userCount, postCount, tagCount, commentCount, reviewCount).join();

        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("users", userCount.join());
        counts.put("posts", postCount.join());
        counts.put("tags", tagCount.join());
        counts.put("comments", commentCount.join());
        counts.put("reviews", reviewCount.join());
        return counts;
    }

    private CompletableFuture<Long> async(Supplier<Long> query) {
        return CompletableFuture.supplyAsync(query, executor);
    }

    /** The most commented posts. A request only reads the last list, so it does not wait for the database. */
    public List<TrendingPost> trending(int limit) {
        List<TrendingPost> snapshot = trendingSnapshot.get();
        if (snapshot == null) {              // only before the first background calculation has finished
            snapshot = calculateTrending();
            trendingSnapshot.compareAndSet(null, snapshot);
        }
        List<TrendingPost> result = new ArrayList<>();
        for (TrendingPost post : snapshot.subList(0, Math.min(limit, snapshot.size()))) {
            // the number of reads is live (an in-memory counter), the comment count is from the last calculation
            result.add(new TrendingPost(post.postId(), post.title(), post.comments(), views.get(post.postId())));
        }
        return result;
    }

    /** Calculates the trending list again in the background, when the application starts and then regularly. */
    @Scheduled(fixedRateString = "${app.trending.refresh-ms}")
    @Async("analyticsExecutor")
    public void refreshTrending() {
        trendingSnapshot.set(calculateTrending());
    }

    /**
     * 1. Read only the postId of every comment (a projection: the other fields are not loaded).
     * 2. Count the comments per post in a HashMap: one pass, O(n).
     * 3. Keep the best MAX_TRENDING posts with a small heap (topK), instead of sorting all the posts.
     * 4. Load those posts with one query (findAllById), not one query per post.
     */
    private List<TrendingPost> calculateTrending() {
        Map<Long, Long> counts = new HashMap<>();
        for (Comment comment : comments.findAllPostIds()) {
            counts.merge(comment.getPostId(), 1L, Long::sum);
        }
        List<Map.Entry<Long, Long>> best = topK(counts, MAX_TRENDING);

        Map<Long, Post> byId = new HashMap<>();
        posts.findAllById(best.stream().map(Map.Entry::getKey).toList()).forEach(post -> byId.put(post.getId(), post));

        List<TrendingPost> result = new ArrayList<>();
        for (Map.Entry<Long, Long> entry : best) {
            Post post = byId.get(entry.getKey());
            if (post != null) {
                result.add(new TrendingPost(post.getId(), post.getTitle(), entry.getValue(), 0));
            }
        }
        return List.copyOf(result);
    }

    /**
     * The k entries with the biggest values, biggest first.
     * A min-heap of size k holds the best entries seen so far; its smallest entry is on top. A new entry
     * replaces the top only if it is bigger. That costs O(n log k), against O(n log n) to sort everything.
     */
    static List<Map.Entry<Long, Long>> topK(Map<Long, Long> counts, int k) {
        PriorityQueue<Map.Entry<Long, Long>> heap = new PriorityQueue<>(Map.Entry.comparingByValue());
        for (Map.Entry<Long, Long> entry : counts.entrySet()) {
            if (heap.size() < k) {
                heap.add(entry);
            } else if (entry.getValue() > heap.peek().getValue()) {
                heap.poll();
                heap.add(entry);
            }
        }
        List<Map.Entry<Long, Long>> result = new ArrayList<>(heap);
        result.sort(Map.Entry.<Long, Long>comparingByValue().reversed());
        return result;
    }
}
