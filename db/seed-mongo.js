// Lab 5 test data for MongoDB: 50,000 comments and 10,000 reviews.
// Post 1 is a "hot" post with 5,000 comments. The other 4,999 posts share the other 45,000.
// Run: mongosh "mongodb://localhost:27017/blogging_platform_v_perf" db/seed-mongo.js
// Start the application once before, so it creates the indexes.

db.comments.deleteMany({});
db.reviews.deleteMany({});

const start = new Date("2025-01-01T00:00:00Z").getTime();
const body = "A comment written for the performance tests. ".repeat(3);

let batch = [];
for (let i = 0; i < 50000; i++) {
    const postId = i < 5000 ? 1 : 2 + (i % 4999);
    batch.push({
        postId: NumberLong(String(postId)),
        authorId: NumberLong(String(2 + (i % 50))),
        authorName: "Perf author " + (1 + (i % 50)),
        body: body,
        createdAt: new Date(start + i * 60000),
        _class: "com.example.Blogging_Platform_V.entity.Comment"
    });
    if (batch.length === 5000) { db.comments.insertMany(batch); batch = []; }
}

for (let i = 0; i < 10000; i++) {
    batch.push({
        postId: NumberLong(String(1 + (i % 5000))),
        reviewerId: NumberLong(String(2 + (i % 50))),
        reviewerName: "Perf author " + (1 + (i % 50)),
        rating: 1 + (i % 5),
        text: "A review written for the performance tests.",
        createdAt: new Date(start + i * 60000),
        _class: "com.example.Blogging_Platform_V.entity.Review"
    });
    if (batch.length === 5000) { db.reviews.insertMany(batch); batch = []; }
}

print("comments: " + db.comments.countDocuments() + ", reviews: " + db.reviews.countDocuments());
