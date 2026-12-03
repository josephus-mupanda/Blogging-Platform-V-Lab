CPU of the JVM: average 13.5 %, peak 64.1 %
Heap after GC: min 52 MB, max 54 MB
Live threads: min 34, max 45
GC: 2 collections, total pause 431 ms, longest 318 ms
Busiest methods (top frame):
    3.4 %  org.springframework.security.crypto.bcrypt.BCrypt.key
    2.7 %  org.springframework.security.crypto.bcrypt.BCrypt.encipher
    2.7 %  java.lang.StringBuilder.<init>
    2.1 %  org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter.invokeHandlerMethod
    1.4 %  java.util.concurrent.ConcurrentHashMap.get
    1.4 %  org.apache.coyote.http11.Http11OutputBuffer$SocketOutputBuffer.end
    1.4 %  com.mongodb.internal.connection.DefaultConnectionPool$OpenConcurrencyLimiter.lambda$tryHandOverOrRelease$4
    1.4 %  org.apache.coyote.AbstractProtocol$ConnectionHandler.register
Busiest application methods (first com.example frame on the stack):
   19.9 %  JwtAuthenticationFilter.doFilterInternal
   10.3 %  AnalyticsService.calculateTrending
    6.2 %  AuthService.login
    6.2 %  JwtService.parse
    4.8 %  1499516777.get
    4.1 %  427391326.get
    4.1 %  1028669185.get
    4.1 %  252477557.get
