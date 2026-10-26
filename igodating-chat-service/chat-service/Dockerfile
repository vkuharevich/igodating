FROM bellsoft/liberica-openjdk-debian:21
WORKDIR /app
COPY target/chat-service.jar app.jar
EXPOSE 9003
ENTRYPOINT ["java", "-jar", "app.jar"]
