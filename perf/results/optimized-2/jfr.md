CPU of the JVM: average 36.5 %, peak 63.4 %
Heap after GC: min 54 MB, max 160 MB
Live threads: min 37, max 53
GC: 96 collections, total pause 3392 ms, longest 1081 ms
Busiest methods (top frame):
    4.7 %  java.util.HashMap.getNode
    3.2 %  java.util.concurrent.ConcurrentHashMap.get
    2.5 %  java.lang.String.hashCode
    1.8 %  java.util.HashMap.putVal
    1.7 %  java.util.regex.Pattern$CharPropertyGreedy.match
    1.6 %  java.util.regex.Pattern.lambda$negate$7
    1.3 %  java.lang.String.charAt
    1.2 %  java.util.HashMap$HashIterator.nextNode
Busiest application methods (first com.example frame on the stack):
   43.6 %  JwtAuthenticationFilter.doFilterInternal
   12.4 %  JwtService.parse
    3.3 %  DiscussionService.comments
    2.4 %  ServiceMonitoring.time
    1.4 %  AnalyticsService.calculateTrending
    1.4 %  DiscussionService.requirePost
    1.0 %  PostService.get
    0.8 %  AnalyticsController$$SpringCGLIB$$0.trending
