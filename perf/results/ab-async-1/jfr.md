CPU of the JVM: average 15.7 %, peak 52.5 %
Heap after GC: min 53 MB, max 55 MB
Live threads: min 37, max 48
GC: 2 collections, total pause 465 ms, longest 384 ms
Busiest methods (top frame):
    4.6 %  java.util.HashMap.getNode
    3.3 %  org.springframework.security.crypto.bcrypt.BCrypt.key
    2.0 %  java.lang.String.<init>
    2.0 %  java.util.Objects.equals
    1.3 %  org.springframework.transaction.support.AbstractPlatformTransactionManager.processCommit
    1.3 %  java.lang.StringBuilder.<init>
    1.3 %  java.nio.ByteBuffer.put
    1.3 %  java.lang.StringLatin1.inflate
Busiest application methods (first com.example frame on the stack):
   22.9 %  AnalyticsService.calculateTrending
   14.4 %  JwtAuthenticationFilter.doFilterInternal
    7.2 %  JwtService.parse
    5.9 %  2111388639.get
    5.2 %  78627526.get
    5.2 %  1455720968.get
    4.6 %  26924967.get
    3.9 %  AuthService.login
