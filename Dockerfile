# syntax=docker/dockerfile:1

############################
# Stage 1 — build the UI   #
############################
FROM node:24-alpine AS frontend
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

############################
# Stage 2 — build the jar  #
############################
FROM maven:3.9-eclipse-temurin-23 AS build
WORKDIR /app/backend

# Resolve dependencies first so this layer is cached unless pom.xml changes
COPY backend/pom.xml .
RUN mvn -B -q dependency:go-offline

# Compile and package the Spring Boot fat-jar (tests skipped in image build)
COPY backend/src ./src
COPY --from=frontend /app/frontend/dist ../frontend/dist
RUN mvn -B -q clean package -DskipTests

############################
# Stage 3 — runtime image  #
############################
FROM eclipse-temurin:23-jre-alpine AS runtime
WORKDIR /app

# Run as an unprivileged user
RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

# Copy only the packaged application from the build stage
COPY --from=build /app/backend/target/riglab-*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
