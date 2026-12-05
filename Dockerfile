# Multi-stage build: stage 1 compiles with Maven, stage 2 only carries the JRE + jar (much smaller image).
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/iran-backend-*.jar app.jar
# Render's free instance has 512 MB RAM: cap the heap so the JVM is not killed.
ENV JAVA_OPTS="-Xmx300m -XX:+UseSerialGC"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
