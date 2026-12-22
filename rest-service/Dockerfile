# Build depuis la racine du repo : docker build -f rest-service/Dockerfile .
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2,id=maven-repo,sharing=locked mvn -B -q -pl rest-service -am package -DskipTests

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /src/rest-service/target/rest-service-1.0.0.jar app.jar
ENTRYPOINT ["java","-jar","/app/app.jar"]
