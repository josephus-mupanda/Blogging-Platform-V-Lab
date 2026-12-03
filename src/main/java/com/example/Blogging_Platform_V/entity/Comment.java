package com.example.Blogging_Platform_V.entity;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A comment, stored in the MongoDB "comments" collection (as in Platform II).
 * Lab 5: comments are always read by post and sorted by date. One index on (postId, createdAt) lets MongoDB
 * find the comments of a post already in date order, instead of sorting them in memory for every request.
 */
@Document("comments")
@CompoundIndex(name = "postId_createdAt", def = "{'postId': 1, 'createdAt': 1}")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Comment {
    @Id
    private String id;

    /** The first field of the compound index above, so comments can still be found by post. */
    private long postId;

    private long authorId;
    private String authorName;
    private String body;
    private Instant createdAt;
}
