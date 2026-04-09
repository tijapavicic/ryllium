FROM eclipse-temurin:17-jre

RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*

WORKDIR /app

# Create directories for uploads and H2 database
RUN mkdir -p /tmp/ryllium/uploads && chmod 777 /tmp/ryllium

COPY target/batch-processor-1.0-SNAPSHOT.jar app.jar

EXPOSE 8081

ENTRYPOINT ["java", "-jar", "app.jar"]

