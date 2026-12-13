# Multi-stage build: stage 1 compiles with Maven, stage 2 only carries the JRE + jar (much smaller image).
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Retry flaky downloads instead of failing the whole deploy on one network hiccup.
ENV MAVEN_OPTS="-Dmaven.wagon.http.retryHandler.count=5 -Daether.connector.http.retryHandler.count=5 -Daether.connector.requestTimeout=60000"

COPY pom.xml .
# Download dependencies in their own layer, so code-only changes rebuild fast.
# -U ignores any cached "not found" result from an earlier failed build.
RUN mvn -B -U -q dependency:resolve dependency:resolve-plugins || mvn -B -U dependency:resolve dependency:resolve-plugins
COPY src ./src
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/iran-backend-*.jar app.jar
# Render's free instance has 512 MB RAM: cap the heap so the JVM is not killed.
# (JAVA_OPTS set in Render's Environment overrides this default.)
ENV JAVA_OPTS="-Xmx220m -Xss512k -XX:MaxMetaspaceSize=160m -XX:ReservedCodeCacheSize=48m -XX:+UseSerialGC -XX:TieredStopAtLevel=1"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
