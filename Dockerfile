FROM eclipse-temurin:17-jdk

WORKDIR /app
COPY . /app

RUN mkdir -p /app/out && javac -d /app/out $(find src -name "*.java")

EXPOSE 8080
CMD ["java", "-cp", "out", "web.WebServer"]
