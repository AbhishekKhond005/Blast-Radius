FROM eclipse-temurin:21-jre
WORKDIR /app
COPY services/escalation-notification/target/escalation-notification.jar app.jar
EXPOSE 8086
ENTRYPOINT ["java", "-jar", "app.jar"]
