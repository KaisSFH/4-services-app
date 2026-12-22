# Build depuis la racine du repo : docker build -f telemetry-service/Dockerfile .
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2,id=maven-repo,sharing=locked mvn -B -q -pl telemetry-service -am package -DskipTests

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /src/telemetry-service/target/telemetry-service-1.0.0.jar app.jar
ENTRYPOINT ["java","-jar","/app/app.jar"]
