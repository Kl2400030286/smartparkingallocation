
# Stage 1: Build the selected application
FROM maven:3.9.11-eclipse-temurin-21 AS build

WORKDIR /app

ARG MODULE=eureka

COPY . .

RUN mvn -B -pl "${MODULE}" -am package -DskipTests \
    && JAR_PATH="$(find "${MODULE}/target" -maxdepth 1 -type f -name '*.jar' ! -name '*.original' | head -n 1)" \
    && test -n "$JAR_PATH" \
    && cp "$JAR_PATH" /app/app.jar

# Stage 2: Run the application
FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=build /app/app.jar app.jar

ENTRYPOINT ["java", "-jar", "app.jar"]
