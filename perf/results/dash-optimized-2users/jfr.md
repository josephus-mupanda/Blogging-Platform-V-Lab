CPU of the JVM: average 19.2 %, peak 62.1 %
Heap after GC: min 51 MB, max 53 MB
Live threads: min 37, max 37
GC: 2 collections, total pause 408 ms, longest 329 ms
Busiest methods (top frame):
    5.9 %  java.util.HashMap.getNode
    3.7 %  org.springframework.security.crypto.bcrypt.BCrypt.key
    2.2 %  org.springframework.context.event.AbstractApplicationEventMulticaster.getApplicationListeners
    2.2 %  org.springframework.context.event.GenericApplicationListenerAdapter.supportsEventType
    1.5 %  org.springframework.security.crypto.bcrypt.BCrypt.encipher
    1.5 %  org.postgresql.jdbc.PgResultSet.getLong
    1.5 %  org.springframework.transaction.interceptor.TransactionAspectSupport$TransactionInfo.bindToThread
    1.5 %  java.lang.ThreadLocal$ThreadLocalMap.getEntry
Busiest application methods (first com.example frame on the stack):
   25.0 %  AnalyticsService.calculateTrending
   11.8 %  1113395667.get
    5.9 %  229113299.get
    5.9 %  JwtService.parse
    5.1 %  AuthService.login
    4.4 %  1060453982.get
    3.7 %  JwtAuthenticationFilter.doFilterInternal
    3.7 %  AnalyticsController$$SpringCGLIB$$0.dashboard
