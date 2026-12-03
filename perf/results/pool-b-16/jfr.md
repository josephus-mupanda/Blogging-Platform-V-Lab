CPU of the JVM: average 12.8 %, peak 75.8 %
Heap after GC: min 54 MB, max 56 MB
Live threads: min 49, max 60
GC: 2 collections, total pause 413 ms, longest 337 ms
Busiest methods (top frame):
    3.2 %  org.bson.AbstractBsonReader.verifyBSONType
    2.3 %  org.springframework.security.crypto.bcrypt.BCrypt.key
    2.3 %  java.util.concurrent.ConcurrentHashMap.get
    2.3 %  org.springframework.util.ObjectUtils.nullSafeEquals
    0.9 %  org.springframework.security.crypto.bcrypt.BCrypt.encipher
    0.9 %  sun.nio.ch.NioSocketImpl.connect
    0.9 %  org.postgresql.jdbc.PgStatement.executeInternal
    0.9 %  org.springframework.web.servlet.mvc.method.annotation.AbstractMessageConverterMethodProcessor.getProducibleMediaTypes
Busiest application methods (first com.example frame on the stack):
   17.7 %  AnalyticsService.calculateTrending
   15.9 %  JwtAuthenticationFilter.doFilterInternal
    7.3 %  645647654.get
    6.4 %  JwtService.parse
    5.9 %  1179923049.get
    5.0 %  1770071133.get
    4.1 %  387444621.get
    3.2 %  AuthService.login
