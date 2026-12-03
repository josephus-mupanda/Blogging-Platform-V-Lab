CPU of the JVM: average 30.4 %, peak 79.2 %
Heap after GC: min 54 MB, max 112 MB
Live threads: min 37, max 52
GC: 70 collections, total pause 2906 ms, longest 1036 ms
Busiest methods (top frame):
    4.4 %  java.util.concurrent.ConcurrentHashMap.get
    4.2 %  java.util.HashMap.getNode
    2.2 %  java.util.HashMap.putVal
    2.0 %  java.lang.String.charAt
    1.9 %  java.lang.String.hashCode
    1.3 %  java.util.regex.Pattern.lambda$negate$7
    1.3 %  org.apache.tomcat.util.buf.MessageBytes.equalsIgnoreCase
    1.2 %  java.util.concurrent.ConcurrentHashMap.putVal
Busiest application methods (first com.example frame on the stack):
   40.0 %  JwtAuthenticationFilter.doFilterInternal
   11.7 %  JwtService.parse
    4.2 %  DiscussionService.comments
    2.8 %  ServiceMonitoring.time
    2.5 %  AnalyticsService.calculateTrending
    2.1 %  PostService.get
    1.5 %  DiscussionService.requirePost
    1.2 %  AnalyticsController$$SpringCGLIB$$0.trending
