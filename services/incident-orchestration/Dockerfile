FROM eclipse-temurin:21-jre
WORKDIR /app
COPY services/incident-orchestration/target/incident-orchestration.jar app.jar
EXPOSE 8085
ENTRYPOINT ["java", "-jar", "app.jar"]
