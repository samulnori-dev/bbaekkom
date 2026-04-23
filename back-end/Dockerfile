# Build
FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /app

# 빌드 효율을 위한 캐싱
COPY gradlew .
COPY gradle gradle
COPY build.gradle .
COPY settings.gradle .

# 라이브러리 먼저 다운로드 (빌드 속도 향상)
RUN chmod +x gradlew && ./gradlew dependencies --no-daemon

# 소스 코드 복사 및 빌드
COPY src src
RUN ./gradlew bootJar --no-daemon

# Runtime
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# 보안을 위한 전용 일반 계정 생성 및 전환
RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

# 빌드 스테이지에서 생성된 결과물만 복사
COPY --from=builder /app/build/libs/*.jar app.jar

# -Xms1024m, -Xmx1024m: 1GB 고정 할당으로 성능 확보 및 리사이징 부하 방지
# -XX:+UseG1GC: 최신 가비지 컬렉터 사용
ENTRYPOINT ["java", "-Xms1024m", "-Xmx1024m", "-XX:+UseG1GC", "-jar", "app.jar"]