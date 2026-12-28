# Used for both apps: --build-arg APP=payment-service or APP=support-agent
FROM eclipse-temurin:25-jre
ARG APP
WORKDIR /app
COPY ${APP}/build/libs/${APP}-0.0.1-SNAPSHOT.jar app.jar
# Not root, so a break-in can do less damage
USER 1000
ENTRYPOINT ["java", "-jar", "app.jar"]
