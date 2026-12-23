FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY src src
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp verify

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S -G app app
COPY --from=build /workspace/target/shortener.jar /app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java","-XX:+UseSerialGC","-XX:MaxRAMPercentage=50","-jar","/app.jar"]
