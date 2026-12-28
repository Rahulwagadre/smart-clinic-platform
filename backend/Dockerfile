# One recipe for every service:  docker build --build-arg MODULE=gateway backend
# Expects built jars: ./mvnw package. There is no RUN step, so the Arm image can be built on any machine.
FROM eclipse-temurin:21-jre-alpine
ARG MODULE
WORKDIR /app
COPY ${MODULE}/target/${MODULE}-*.jar app.jar
USER 1000
# Containers can swap addresses when they restart, so an address is remembered for 1 second instead of 30.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-Dsun.net.inetaddr.ttl=1", "-jar", "app.jar"]
