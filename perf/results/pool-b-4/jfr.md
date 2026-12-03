CPU of the JVM: average 18.8 %, peak 54.8 %
Heap after GC: min 52 MB, max 54 MB
Live threads: min 37, max 48
GC: 2 collections, total pause 514 ms, longest 404 ms
Busiest methods (top frame):
    5.9 %  org.springframework.security.crypto.bcrypt.BCrypt.key
    4.2 %  java.util.HashMap.getNode
    2.5 %  java.util.concurrent.ConcurrentHashMap.get
    1.7 %  com.mongodb.internal.connection.ByteBufferBsonOutput.writeOnArrayAscii
    1.7 %  io.jsonwebtoken.impl.io.Streams.reader
    1.7 %  java.lang.String.charAt
    1.7 %  com.mongodb.internal.connection.ReplyMessage.<init>
    1.7 %  org.apache.catalina.connector.CoyoteInputStream.<init>
Busiest application methods (first com.example frame on the stack):
   15.3 %  JwtService.parse
   14.4 %  JwtAuthenticationFilter.doFilterInternal
    9.3 %  AnalyticsService.calculateTrending
    8.5 %  1873337540.get
    7.6 %  AuthService.login
    4.2 %  297312264.get
    4.2 %  542254458.get
    3.4 %  1081989685.get
