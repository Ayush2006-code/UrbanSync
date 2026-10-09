# Optional container build for cloud hosts that deploy from a Dockerfile (Render, Railway, Fly.io, a VPS ...).
# Stage 1 builds the WAR with Maven (unit tests run here too); stage 2 runs it on Tomcat 10.1 + Java 21.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
COPY database ./database
RUN mvn -B clean package

FROM tomcat:10.1-jdk21-temurin
RUN rm -rf /usr/local/tomcat/webapps/*
COPY --from=build /src/target/urbansync.war /usr/local/tomcat/webapps/urbansync.war
ENV URBANSYNC_ENV=production
EXPOSE 8080
# Database settings are supplied by the host as environment variables:
# URBANSYNC_DB_URL, URBANSYNC_DB_USER, URBANSYNC_DB_PASSWORD (and optionally URBANSYNC_BASE_URL)
CMD ["catalina.sh", "run"]
