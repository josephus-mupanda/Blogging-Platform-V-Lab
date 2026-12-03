CPU of the JVM: average 37.4 %, peak 92.3 %
Heap after GC: min 53 MB, max 93 MB
Live threads: min 37, max 53
GC: 103 collections, total pause 3477 ms, longest 1234 ms
Busiest methods (top frame):
    5.0 %  java.util.HashMap.getNode
    3.2 %  java.util.concurrent.ConcurrentHashMap.get
    2.5 %  java.lang.String.charAt
    2.0 %  java.lang.String.hashCode
    1.9 %  java.util.HashMap.putVal
    1.4 %  java.util.regex.Pattern.lambda$negate$7
    1.4 %  java.util.regex.Pattern$CharPropertyGreedy.match
    1.3 %  java.lang.invoke.Invokers$Holder.invokeExact_MT
Busiest application methods (first com.example frame on the stack):
   40.2 %  JwtAuthenticationFilter.doFilterInternal
   13.3 %  JwtService.parse
    3.5 %  DiscussionService.comments
    2.1 %  ServiceMonitoring.time
    1.8 %  AnalyticsService.calculateTrending
    1.1 %  DiscussionService.requirePost
    1.1 %  PostService.get
    0.7 %  PostController$$SpringCGLIB$$0.get
