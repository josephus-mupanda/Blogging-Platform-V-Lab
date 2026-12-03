CPU of the JVM: average 12.3 %, peak 54.9 %
Heap after GC: min 53 MB, max 54 MB
Live threads: min 34, max 45
GC: 2 collections, total pause 359 ms, longest 281 ms
Busiest methods (top frame):
    4.8 %  java.util.HashMap.getNode
    3.4 %  org.springframework.security.crypto.bcrypt.BCrypt.key
    2.1 %  org.springframework.security.crypto.bcrypt.BCrypt.encipher
    2.1 %  java.nio.Buffer.session
    1.4 %  org.springframework.security.web.access.intercept.AuthorizationFilter.doFilter
    1.4 %  org.apache.tomcat.util.http.parser.HttpParser.readToken
    1.4 %  org.springframework.http.converter.json.AbstractJackson2HttpMessageConverter.writeInternal
    1.4 %  org.apache.catalina.connector.Request.parseLocales
Busiest application methods (first com.example frame on the stack):
   18.5 %  JwtAuthenticationFilter.doFilterInternal
   13.0 %  AnalyticsService.calculateTrending
    8.9 %  JwtService.parse
    6.8 %  490912619.get
    5.5 %  AuthService.login
    4.1 %  1765195990.get
    4.1 %  520226560.get
    3.4 %  237163087.get
