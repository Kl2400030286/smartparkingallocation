
FROM maven:3.9.11-eclipse-temurin-21 AS build

WORKDIR /app

COPY . .

ARG MODULE

RUN mvn -q -pl ${MODULE} -am package -DskipTests


FROM eclipse-temurin:21-jre

WORKDIR /app

ARG MODULE

COPY --from=build /app/${MODULE}/target/*.jar app.jar

ENTRYPOINT ["java", "-jar", "app.jar"]
