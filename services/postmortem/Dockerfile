FROM eclipse-temurin:21-jre
WORKDIR /app
COPY services/postmortem/target/postmortem.jar app.jar
EXPOSE 8089
ENTRYPOINT ["java", "-jar", "app.jar"]
