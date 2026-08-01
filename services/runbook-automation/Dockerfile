FROM eclipse-temurin:21-jre
WORKDIR /app
COPY services/runbook-automation/target/runbook-automation.jar app.jar
EXPOSE 8088
ENTRYPOINT ["java", "-jar", "app.jar"]
