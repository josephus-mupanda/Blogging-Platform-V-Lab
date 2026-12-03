CPU of the JVM: average 32.1 %, peak 100.0 %
Heap after GC: min 59 MB, max 1024 MB
Live threads: min 31, max 45
GC: 381 collections, total pause 244027 ms, longest 5957 ms
Busiest methods (top frame):
    7.8 %  java.util.HashMap.getNode
    2.4 %  java.util.HashMap.putVal
    2.0 %  java.util.concurrent.ConcurrentHashMap.get
    2.0 %  java.lang.String.<init>
    1.4 %  java.lang.String.charAt
    1.3 %  jakarta.servlet.http.HttpServletRequestWrapper.getMethod
    1.1 %  java.util.HashMap$HashIterator.nextNode
    1.0 %  java.lang.String.hashCode
Busiest application methods (first com.example frame on the stack):
   26.8 %  JwtAuthenticationFilter.doFilterInternal
   12.6 %  AnalyticsService.trending
    7.5 %  JwtService.parse
    6.1 %  DiscussionService.comments
    5.8 %  PostService.list
    2.5 %  DiscussionService.requirePost
    1.7 %  ServiceMonitoring.time
    1.1 %  PostService.get
