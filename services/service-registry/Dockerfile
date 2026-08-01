FROM eclipse-temurin:21-jre
WORKDIR /app
COPY services/service-registry/target/service-registry.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "app.jar"]
