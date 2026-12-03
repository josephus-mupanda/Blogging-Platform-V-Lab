CPU of the JVM: average 14.4 %, peak 60.8 %
Heap after GC: min 53 MB, max 57 MB
Live threads: min 37, max 48
GC: 2 collections, total pause 688 ms, longest 614 ms
Busiest methods (top frame):
    7.2 %  java.util.HashMap.getNode
    3.6 %  org.springframework.security.crypto.bcrypt.BCrypt.key
    2.2 %  java.lang.String.<init>
    2.2 %  java.lang.invoke.DirectMethodHandle.allocateInstance
    2.2 %  org.springframework.data.mongodb.core.MongoTemplate$ProjectingReadCallback.doWith
    1.4 %  org.springframework.security.crypto.bcrypt.BCrypt.encipher
    1.4 %  jdk.jfr.internal.event.EventConfiguration.shouldCommit
    1.4 %  java.util.HashMap.putVal
Busiest application methods (first com.example frame on the stack):
   29.7 %  AnalyticsService.calculateTrending
   13.8 %  JwtAuthenticationFilter.doFilterInternal
    5.1 %  AuthService.login
    5.1 %  607996400.get
    3.6 %  1808251196.get
    2.9 %  1516696158.get
    1.4 %  1989488772.get
    1.4 %  AnalyticsController$$SpringCGLIB$$0.dashboard
