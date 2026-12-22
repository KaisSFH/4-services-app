# Build depuis la racine du repo : docker build -f soap-service/Dockerfile .
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2,id=maven-repo,sharing=locked mvn -B -q -pl soap-service -am package -DskipTests

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /src/soap-service/target/soap-service-1.0.0.jar app.jar
ENTRYPOINT ["java","-jar","/app/app.jar"]
