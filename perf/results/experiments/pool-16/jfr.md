CPU of the JVM: average 9.4 %, peak 50.5 %
Heap after GC: min 52 MB, max 56 MB
Live threads: min 49, max 60
GC: 2 collections, total pause 389 ms, longest 306 ms
Busiest methods (top frame):
    6.1 %  org.springframework.security.crypto.bcrypt.BCrypt.key
    5.2 %  java.util.concurrent.ConcurrentHashMap.get
    4.3 %  org.springframework.util.LinkedCaseInsensitiveMap.isEmpty
    3.5 %  java.util.HashMap.getNode
    2.6 %  org.springframework.data.repository.core.support.RepositoryFactorySupport$ImplementationMethodExecutionInterceptor.invoke
    1.7 %  org.springframework.data.jpa.repository.support.SimpleJpaRepository.count
    1.7 %  org.postgresql.core.v3.QueryExecutorImpl.processResults
    1.7 %  org.apache.coyote.http11.Http11Processor.service
Busiest application methods (first com.example frame on the stack):
   14.8 %  JwtAuthenticationFilter.doFilterInternal
   12.2 %  1289272486.get
   12.2 %  AnalyticsService.calculateTrending
    9.6 %  JwtService.parse
    7.0 %  AuthService.login
    6.1 %  815426087.get
    4.3 %  52576630.get
    4.3 %  854296324.get
