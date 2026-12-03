CPU of the JVM: average 13.4 %, peak 60.8 %
Heap after GC: min 53 MB, max 55 MB
Live threads: min 41, max 52
GC: 2 collections, total pause 347 ms, longest 267 ms
Busiest methods (top frame):
    6.5 %  java.util.HashMap.getNode
    3.2 %  org.springframework.security.crypto.bcrypt.BCrypt.encipher
    3.2 %  java.util.Objects.equals
    2.6 %  org.springframework.security.crypto.bcrypt.BCrypt.key
    2.6 %  com.mongodb.client.internal.MongoBatchCursorAdapter.getNextInBatch
    1.9 %  java.util.concurrent.locks.AbstractQueuedSynchronizer$ConditionObject.awaitNanos
    1.9 %  org.springframework.data.mongodb.core.convert.DocumentAccessor.getRawId
    1.3 %  java.util.concurrent.locks.ReentrantLock$Sync.isHeldExclusively
Busiest application methods (first com.example frame on the stack):
   29.2 %  AnalyticsService.calculateTrending
   15.6 %  JwtAuthenticationFilter.doFilterInternal
    6.5 %  AuthService.login
    4.5 %  1620722063.get
    3.9 %  417556198.get
    3.2 %  190073458.get
    3.2 %  JwtService.parse
    2.6 %  65497623.get
