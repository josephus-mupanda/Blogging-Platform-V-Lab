CPU of the JVM: average 11.2 %, peak 46.8 %
Heap after GC: min 83 MB, max 208 MB
Live threads: min 31, max 41
GC: 2 collections, total pause 876 ms, longest 855 ms
Busiest methods (top frame):
    4.0 %  org.springframework.security.crypto.bcrypt.BCrypt.key
    1.7 %  org.springframework.security.crypto.bcrypt.BCrypt.encipher
    1.7 %  java.lang.invoke.DirectMethodHandle.allocateInstance
    1.1 %  java.util.TreeSet.first
    1.1 %  java.nio.Buffer.<init>
    1.1 %  org.hibernate.resource.transaction.backend.jdbc.internal.JdbcResourceLocalTransactionCoordinatorImpl.afterCompletionCallback
    1.1 %  io.jsonwebtoken.io.Base64.decodeFast
    1.1 %  java.lang.ThreadLocal.get
Busiest application methods (first com.example frame on the stack):
   37.5 %  AnalyticsService.dashboard
   13.6 %  JwtAuthenticationFilter.doFilterInternal
   11.4 %  JwtService.parse
    5.7 %  AuthService.login
    1.1 %  AnalyticsController$$SpringCGLIB$$0.dashboard
    0.6 %  ServiceMonitoring.leaving
    0.6 %  TokenBlacklist.sha256
