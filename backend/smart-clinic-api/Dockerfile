# Expects a built jar: ./mvnw package. There is no RUN step, so the Arm image can be built on any machine.
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY target/smart-clinic-api-*.jar app.jar
USER 1000
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-jar", "app.jar"]
