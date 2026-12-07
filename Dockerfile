# Build
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# Run
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 1001 app
COPY --from=build /src/target/tanroads-billing-*.jar app.jar
USER app
EXPOSE 8080
ENV TZ=Africa/Dar_es_Salaam
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
