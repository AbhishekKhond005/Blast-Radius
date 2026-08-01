FROM eclipse-temurin:21-jre
WORKDIR /app
COPY services/war-room/target/war-room.jar app.jar
EXPOSE 8087
ENTRYPOINT ["java", "-jar", "app.jar"]
