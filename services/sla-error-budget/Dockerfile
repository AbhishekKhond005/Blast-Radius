FROM eclipse-temurin:21-jre
WORKDIR /app
COPY services/sla-error-budget/target/sla-error-budget.jar app.jar
EXPOSE 8091
ENTRYPOINT ["java", "-jar", "app.jar"]
