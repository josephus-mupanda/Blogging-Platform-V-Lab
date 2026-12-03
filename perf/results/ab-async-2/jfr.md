CPU of the JVM: average 14.0 %, peak 51.4 %
Heap after GC: min 52 MB, max 54 MB
Live threads: min 37, max 48
GC: 2 collections, total pause 481 ms, longest 383 ms
Busiest methods (top frame):
    5.0 %  org.springframework.security.crypto.bcrypt.BCrypt.key
    4.1 %  org.springframework.data.convert.CustomConversions.getCustomReadTarget
    3.3 %  org.springframework.core.convert.support.GenericConversionService.canConvert
    2.5 %  org.springframework.security.crypto.bcrypt.BCrypt.encipher
    2.5 %  java.lang.invoke.DirectMethodHandle.allocateInstance
    2.5 %  java.util.HashMap.getNode
    1.7 %  org.springframework.security.web.FilterChainProxy.doFilterInternal
    1.7 %  java.lang.Class.getComponentType
Busiest application methods (first com.example frame on the stack):
   29.8 %  AnalyticsService.calculateTrending
    9.1 %  JwtAuthenticationFilter.doFilterInternal
    7.4 %  AuthService.login
    5.8 %  808169780.get
    5.0 %  JwtService.parse
    4.1 %  1323600614.get
    3.3 %  2144424826.get
    3.3 %  AnalyticsController$$SpringCGLIB$$0.dashboard
