CPU of the JVM: average 27.0 %, peak 100.0 %
Heap after GC: min 67 MB, max 1024 MB
Live threads: min 31, max 44
GC: 414 collections, total pause 342342 ms, longest 13271 ms
Busiest methods (top frame):
    6.6 %  java.util.HashMap.getNode
    3.6 %  java.util.concurrent.ConcurrentHashMap.get
    2.9 %  java.lang.String.<init>
    1.5 %  java.lang.String.hashCode
    1.4 %  org.springframework.util.ObjectUtils.nullSafeEquals
    1.1 %  java.util.HashMap.putVal
    1.1 %  org.springframework.data.mongodb.core.convert.MappingMongoConverter$DefaultConversionContext.convert
    1.1 %  jakarta.servlet.http.HttpServletRequestWrapper.getMethod
Busiest application methods (first com.example frame on the stack):
   20.0 %  JwtAuthenticationFilter.doFilterInternal
   18.6 %  AnalyticsService.trending
    6.5 %  PostService.list
    5.2 %  JwtService.parse
    4.4 %  DiscussionService.comments
    3.4 %  DiscussionService.requirePost
    2.1 %  DiscussionService.addComment
    1.8 %  ServiceMonitoring.time
