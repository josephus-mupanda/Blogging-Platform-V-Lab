CPU of the JVM: average 9.8 %, peak 42.4 %
Heap after GC: min 88 MB, max 193 MB
Live threads: min 31, max 42
GC: 2 collections, total pause 725 ms, longest 712 ms
Busiest methods (top frame):
    2.0 %  org.springframework.security.crypto.bcrypt.BCrypt.key
    2.0 %  java.net.Socket$SocketInputStream.read
    2.0 %  java.lang.String.hashCode
    1.4 %  org.hibernate.sql.results.jdbc.internal.JdbcValuesResultSetImpl.<init>
    1.4 %  org.apache.catalina.connector.Connector.getEncodedReverseSolidusHandlingInternal
    1.4 %  jakarta.servlet.http.HttpServletRequestWrapper.getServletPath
    1.4 %  jakarta.servlet.ServletRequestWrapper.isSecure
    1.4 %  org.springframework.aop.aspectj.AspectJAfterAdvice.invoke
Busiest application methods (first com.example frame on the stack):
   38.5 %  AnalyticsService.dashboard
   18.9 %  JwtAuthenticationFilter.doFilterInternal
    3.4 %  JwtService.parse
    2.7 %  AuthService.login
    2.7 %  AnalyticsController$$SpringCGLIB$$0.dashboard
    1.4 %  ServiceMonitoring.time
    1.4 %  ServiceMonitoring.leaving
    0.7 %  TokenBlacklist.sha256
