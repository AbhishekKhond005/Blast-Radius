FROM eclipse-temurin:21-jre
WORKDIR /app
COPY services/anomaly-detection/target/anomaly-detection.jar app.jar
EXPOSE 8084
ENTRYPOINT ["java", "-jar", "app.jar"]
