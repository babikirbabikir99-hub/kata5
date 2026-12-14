FROM maven:3.9.13-eclipse-temurin-21-alpine AS build
WORKDIR /app
COPY pom.xml .
COPY src src
RUN mvn -B package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/classes ./classes
ENTRYPOINT ["java", "-cp", "classes", "software.ulpgc.kata5.Main"]