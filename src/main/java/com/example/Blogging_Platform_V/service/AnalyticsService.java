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
import org.springframework.stereotype.Service;

@Service
public class AnalyticsService {
    private final UserRepository users;
    private final PostRepository posts;
    private final TagRepository tags;
    private final CommentRepository comments;
    private final ReviewRepository reviews;

    public AnalyticsService(UserRepository users, PostRepository posts, TagRepository tags,
                            CommentRepository comments, ReviewRepository reviews) {
        this.users = users;
        this.posts = posts;
        this.tags = tags;
        this.comments = comments;
        this.reviews = reviews;
    }

    /** How many records each repository holds (count() comes with every repository). */
    public Map<String, Long> dashboard() {
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("users", users.count());
        counts.put("posts", posts.count());
        counts.put("tags", tags.count());
        counts.put("comments", comments.count());
        counts.put("reviews", reviews.count());
        return counts;
    }

    /**
     * The most commented posts (Lab 5 baseline, first version).
     * 1. Read every comment and count them per post in a HashMap.
     * 2. Sort all the posts by their count.
     * 3. Load the first "limit" posts one by one.
     */
    public List<TrendingPost> trending(int limit) {
        Map<Long, Long> counts = new HashMap<>();
        for (Comment comment : comments.findAll()) {
            counts.merge(comment.getPostId(), 1L, Long::sum);
        }

        List<Map.Entry<Long, Long>> sorted = new ArrayList<>(counts.entrySet());
        sorted.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));

        List<TrendingPost> result = new ArrayList<>();
        for (Map.Entry<Long, Long> entry : sorted.subList(0, Math.min(limit, sorted.size()))) {
            Post post = posts.findById(entry.getKey()).orElse(null);
            if (post != null) {
                result.add(new TrendingPost(post.getId(), post.getTitle(), entry.getValue()));
            }
        }
        return result;
    }
}
