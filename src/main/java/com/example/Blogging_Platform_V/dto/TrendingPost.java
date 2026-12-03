package com.example.Blogging_Platform_V.dto;

/** One line of the trending list: a post, how many comments it has and how many times it was read. */
public record TrendingPost(Long postId, String title, long comments, long views) {
}
