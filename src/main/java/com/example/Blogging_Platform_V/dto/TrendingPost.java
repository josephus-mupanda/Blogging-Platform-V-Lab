package com.example.Blogging_Platform_V.dto;

/** One line of the trending list: a post and how many comments it has. */
public record TrendingPost(Long postId, String title, long comments) {
}
