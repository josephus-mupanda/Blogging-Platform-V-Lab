CPU of the JVM: average 13.1 %, peak 67.4 %
Heap after GC: min 54 MB, max 56 MB
Live threads: min 35, max 46
GC: 2 collections, total pause 410 ms, longest 336 ms
Busiest methods (top frame):
    5.3 %  org.springframework.security.crypto.bcrypt.BCrypt.key
    3.6 %  org.springframework.core.ResolvableType.isAssignableFrom
    2.4 %  org.bson.codecs.DocumentCodec.decode
    2.4 %  java.util.HashMap.getNode
    2.4 %  java.util.HashMap.hash
    1.8 %  io.jsonwebtoken.impl.ParameterMap.<init>
    1.8 %  org.springframework.util.ObjectUtils.nullSafeEquals
    1.8 %  java.lang.invoke.MethodHandleImpl.makePairwiseConvert
Busiest application methods (first com.example frame on the stack):
   27.8 %  AnalyticsService.calculateTrending
   15.4 %  JwtAuthenticationFilter.doFilterInternal
    9.5 %  JwtService.parse
    5.9 %  AuthService.login
    4.7 %  333991213.get
    4.1 %  483047925.get
    1.8 %  1682448974.get
    1.8 %  AnalyticsController$$SpringCGLIB$$0.dashboard
