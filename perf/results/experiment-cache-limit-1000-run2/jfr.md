CPU of the JVM: average 23.5 %, peak 66.2 %
Heap after GC: min 53 MB, max 82 MB
Live threads: min 37, max 53
GC: 46 collections, total pause 3150 ms, longest 1221 ms
Busiest methods (top frame):
    4.6 %  java.util.HashMap.getNode
    3.4 %  java.util.concurrent.ConcurrentHashMap.get
    2.4 %  java.lang.String.charAt
    1.6 %  java.util.HashMap.putVal
    1.4 %  java.util.regex.Pattern.lambda$negate$7
    1.4 %  java.lang.ThreadLocal$ThreadLocalMap.getEntry
    1.2 %  java.lang.String.hashCode
    0.9 %  java.lang.AbstractStringBuilder.ensureCapacityInternal
Busiest application methods (first com.example frame on the stack):
   39.3 %  JwtAuthenticationFilter.doFilterInternal
    9.5 %  JwtService.parse
    6.3 %  DiscussionService.comments
    5.6 %  AnalyticsService.calculateTrending
    2.2 %  DiscussionService.requirePost
    2.0 %  ServiceMonitoring.time
    1.2 %  AnalyticsController$$SpringCGLIB$$0.trending
    1.1 %  PostService.get
