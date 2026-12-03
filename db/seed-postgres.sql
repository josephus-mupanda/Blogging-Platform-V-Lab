-- Lab 5 test data for PostgreSQL: 50 authors, 5,000 posts, 20 tags, 2 tags per post.
-- Used by the baseline and by the optimized runs, so both are measured on the same data.
-- 1. Start the application once on the test database, so Hibernate creates the tables.
-- 2. Run: psql -h localhost -p 5433 -U postgres -d blogging_platform_v_perf -f db/seed-postgres.sql

INSERT INTO users (username, email, display_name, password, role)
-- The password is not a real BCrypt hash, so these users cannot log in. They are only test data.
SELECT 'perf-author-' || n, 'perf-author-' || n || '@example.test', 'Perf author ' || n, 'not-a-login', 'AUTHOR'
FROM generate_series(1, 50) n
ON CONFLICT (username) DO NOTHING;

INSERT INTO tags (name)
SELECT 'perf-tag-' || n FROM generate_series(0, 19) n
ON CONFLICT (name) DO NOTHING;

-- Every 50th post contains the word "springneedle", so a keyword search finds 100 posts.
INSERT INTO posts (author_id, title, body, created_at, updated_at, version)
SELECT u.id, 'Performance post ' || n,
       CASE WHEN n % 50 = 0 THEN 'springneedle ' ELSE '' END || repeat('Performance article content about the blog. ', 20),
       timestamp '2025-01-01' + n * interval '1 minute',
       timestamp '2025-01-01' + n * interval '1 minute',
       0
FROM generate_series(1, 5000) n
JOIN (SELECT id, row_number() OVER (ORDER BY id) AS rn FROM users WHERE username LIKE 'perf-author-%') u
  ON u.rn = ((n - 1) % 50) + 1
ON CONFLICT (title) DO NOTHING;

INSERT INTO post_tags (post_id, tag_id)
SELECT p.id, t.id
FROM posts p JOIN tags t
  ON t.name IN ('perf-tag-' || (p.id % 20), 'perf-tag-' || ((p.id + 1) % 20))
WHERE p.title LIKE 'Performance post %'
ON CONFLICT DO NOTHING;

VACUUM (ANALYZE) users, posts, tags, post_tags;
