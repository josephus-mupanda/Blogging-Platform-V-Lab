CPU of the JVM: average 35.1 %, peak 100.0 %
Heap after GC: min 59 MB, max 1024 MB
Live threads: min 31, max 44
GC: 469 collections, total pause 321109 ms, longest 4846 ms
Busiest methods (top frame):
    6.0 %  java.util.HashMap.getNode
    2.7 %  java.lang.String.<init>
    2.6 %  java.util.concurrent.ConcurrentHashMap.get
    2.4 %  java.util.HashMap.putVal
    1.4 %  java.lang.String.charAt
    1.4 %  java.util.regex.CharPredicates.lambda$CONTROL$1
    1.2 %  java.lang.ThreadLocal$ThreadLocalMap.getEntry
    1.0 %  java.util.concurrent.ConcurrentHashMap.putVal
Busiest application methods (first com.example frame on the stack):
   25.7 %  JwtAuthenticationFilter.doFilterInternal
   15.1 %  AnalyticsService.trending
    6.8 %  JwtService.parse
    5.7 %  DiscussionService.comments
    5.3 %  PostService.list
    2.3 %  DiscussionService.requirePost
    1.4 %  ServiceMonitoring.time
    1.2 %  PostService.get
