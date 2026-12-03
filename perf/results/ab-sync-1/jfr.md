CPU of the JVM: average 9.8 %, peak 51.2 %
Heap after GC: min 85 MB, max 185 MB
Live threads: min 31, max 42
GC: 2 collections, total pause 1922 ms, longest 1902 ms
Busiest methods (top frame):
    7.2 %  org.springframework.security.crypto.bcrypt.BCrypt.key
    2.6 %  org.hibernate.engine.jdbc.internal.JdbcCoordinatorImpl.afterTransaction
    2.0 %  java.util.LinkedHashMap$LinkedValues.toArray
    1.3 %  jakarta.servlet.http.HttpServletRequestWrapper.getMethod
    1.3 %  java.lang.invoke.Invokers$Holder.linkToTargetMethod
    1.3 %  com.mongodb.assertions.Assertions.assertNotNull
    1.3 %  org.bson.io.ByteBufferBsonInput.ensureOpen
    1.3 %  java.lang.ThreadLocal$ThreadLocalMap.getEntryAfterMiss
Busiest application methods (first com.example frame on the stack):
   35.3 %  AnalyticsService.dashboard
   14.4 %  JwtAuthenticationFilter.doFilterInternal
    7.8 %  AuthService.login
    6.5 %  JwtService.parse
    5.2 %  AnalyticsController$$SpringCGLIB$$0.dashboard
    0.7 %  UserService.getByUsername
    0.7 %  TokenBlacklist.sha256
