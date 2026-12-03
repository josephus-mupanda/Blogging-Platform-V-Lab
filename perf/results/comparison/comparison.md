| Request | Baseline avg | Optimized avg | Change | Baseline p95 | Optimized p95 | Baseline req/s | Optimized req/s |
|---|---:|---:|---:|---:|---:|---:|---:|
| Feed (page of posts) | 162.9 ms | 64.7 ms | -60 % | 855.0 ms | 272.0 ms | 111.0 | 299.1 |
| Search (keyword) | 1113.3 ms | 20.7 ms | -98 % | 1851.0 ms | 96.0 ms | 16.4 | 921.7 |
| Post detail | 11.6 ms | 8.6 ms | -26 % | 45.5 ms | 41.0 ms | 1567.8 | 2100.7 |
| Comments (hot post 1) | 244.8 ms | 120.3 ms | -51 % | 399.5 ms | 274.5 ms | 75.8 | 158.1 |
| Comments (random post) | 38.8 ms | 27.0 ms | -30 % | 78.5 ms | 54.5 ms | 473.2 | 678.3 |
| Dashboard (analytics) | 349.9 ms | 6.0 ms | -98 % | 509.0 ms | 28.0 ms | 52.6 | 3026.8 |
| Add comment (write) | 96.7 ms | 80.8 ms | -16 % | 222.0 ms | 250.0 ms | 80.0 | 93.7 |
| Trending posts (analytics) | 133897.0 ms | 5.6 ms | -100 % | 183273.0 ms | 31.5 ms | 0.2 | 3197.6 |
