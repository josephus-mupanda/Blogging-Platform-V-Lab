CPU of the JVM: average 18.0 %, peak 51.6 %
Heap after GC: min 54 MB, max 56 MB
Live threads: min 41, max 52
GC: 2 collections, total pause 447 ms, longest 364 ms
Busiest methods (top frame):
    4.5 %  org.springframework.security.crypto.bcrypt.BCrypt.key
    2.8 %  org.springframework.context.event.GenericApplicationListenerAdapter.supportsEventType
    1.7 %  java.util.HashMap.getNode
    1.7 %  org.hibernate.type.descriptor.jdbc.BigIntJdbcType$2.doExtract
    1.7 %  java.lang.String.<init>
    1.7 %  org.springframework.data.convert.CustomConversions$ConversionTargetsCache.computeIfAbsent
    1.1 %  sun.nio.cs.UTF_8$Encoder.encodeBufferLoop
    1.1 %  com.mongodb.internal.connection.InternalStreamConnection.receiveCommandMessageResponse
Busiest application methods (first com.example frame on the stack):
   24.2 %  AnalyticsService.calculateTrending
   11.2 %  JwtAuthenticationFilter.doFilterInternal
    7.9 %  1370628463.get
    7.3 %  JwtService.parse
    5.6 %  AuthService.login
    3.4 %  1212470910.get
    2.8 %  464370756.get
    2.2 %  1973327553.get
