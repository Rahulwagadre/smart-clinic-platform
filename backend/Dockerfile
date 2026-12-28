# One recipe for every service:  docker build --build-arg MODULE=gateway backend
# Expects built jars: ./mvnw package. There is no RUN step, so the Arm image can be built on any machine.
FROM eclipse-temurin:21-jre-alpine
ARG MODULE
WORKDIR /app
COPY ${MODULE}/target/${MODULE}-*.jar app.jar
USER 1000
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-jar", "app.jar"]
