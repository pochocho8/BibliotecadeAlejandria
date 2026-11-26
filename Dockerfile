FROM maven:3.9-eclipse-temurin-21-alpine AS builder
WORKDIR /workspace
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src/ src/
RUN mvn -B clean package -DskipTests

FROM tomcat:10.1-jdk21-temurin-jammy AS runtime
RUN rm -rf /usr/local/tomcat/webapps/*
COPY --from=builder /workspace/target/libreria-alejandria.war /usr/local/tomcat/webapps/ROOT.war
EXPOSE 8080