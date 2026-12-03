CPU of the JVM: average 18.2 %, peak 58.0 %
Heap after GC: min 53 MB, max 56 MB
Live threads: min 35, max 46
GC: 2 collections, total pause 616 ms, longest 507 ms
Busiest methods (top frame):
    5.2 %  java.util.HashMap.getNode
    3.2 %  java.util.concurrent.ConcurrentHashMap.get
    3.2 %  java.lang.invoke.DirectMethodHandle.allocateInstance
    2.6 %  java.lang.String.<init>
    2.6 %  org.bson.ByteBufNIO.get
    1.9 %  org.springframework.security.crypto.bcrypt.BCrypt.key
    1.9 %  org.bson.types.ObjectId.<init>
    1.9 %  java.util.LinkedHashMap.get
Busiest application methods (first com.example frame on the stack):
   34.4 %  AnalyticsService.calculateTrending
   15.6 %  JwtAuthenticationFilter.doFilterInternal
    5.2 %  JwtService.parse
    5.2 %  1080445759.get
    3.9 %  110030999.get
    3.9 %  948920316.get
    2.6 %  2021088885.get
    1.9 %  AuthService.login
