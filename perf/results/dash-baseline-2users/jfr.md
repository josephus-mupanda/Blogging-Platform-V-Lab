CPU of the JVM: average 10.4 %, peak 54.5 %
Heap after GC: min 79 MB, max 180 MB
Live threads: min 31, max 31
GC: 2 collections, total pause 474 ms, longest 458 ms
Busiest methods (top frame):
    2.9 %  org.springframework.security.crypto.bcrypt.BCrypt.key
    2.3 %  org.springframework.security.crypto.bcrypt.BCrypt.encipher
    1.2 %  java.util.HashMap.getNode
    1.2 %  java.lang.ThreadLocal.get
    1.2 %  org.apache.catalina.core.StandardContext.unbind
    1.2 %  java.lang.String.indexOf
    1.2 %  io.jsonwebtoken.impl.DefaultJwtParser.verifySignature
    1.2 %  java.lang.invoke.Invokers$Holder.linkToTargetMethod
Busiest application methods (first com.example frame on the stack):
   32.7 %  AnalyticsService.dashboard
   18.7 %  JwtAuthenticationFilter.doFilterInternal
   11.1 %  JwtService.parse
    5.3 %  AuthService.login
    3.5 %  AnalyticsController$$SpringCGLIB$$0.dashboard
    0.6 %  TokenBlacklist.sha256
    0.6 %  JwtAuthenticationFilter.logIn
