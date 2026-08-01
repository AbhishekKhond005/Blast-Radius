FROM eclipse-temurin:21-jre
WORKDIR /app
COPY services/chaos-demo-generator/target/chaos-demo-generator.jar app.jar
EXPOSE 8090
ENTRYPOINT ["java", "-jar", "app.jar"]
