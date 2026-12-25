# 1. Build the Angular app
FROM node:24-alpine AS web
WORKDIR /web
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

# 2. Build the Spring Boot app, with the Angular app inside it
FROM maven:3.9-eclipse-temurin-21 AS api
WORKDIR /api
COPY backend/pom.xml backend/maven-settings.xml ./
# Google's copy of Maven Central first, then Maven Central itself.
RUN mvn -q -B -s maven-settings.xml dependency:go-offline || mvn -q -B dependency:go-offline
COPY backend/src ./src
COPY --from=web /web/dist/frontend/browser ./src/main/resources/static
RUN (mvn -q -B -s maven-settings.xml package -DskipTests || mvn -q -B package -DskipTests) \
 && java -Djarmode=tools -jar target/player-auction.jar extract --destination /app

# 3. Run it
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=api /app ./
# Start once without a database and keep the loaded classes, which makes real starts quicker.
RUN java -XX:ArchiveClassesAtExit=app.jsa -XX:+UseSerialGC -Dspring.context.exit=onRefresh -Dspring.flyway.enabled=false -jar player-auction.jar
RUN useradd --system app
USER app
ENV JAVA_TOOL_OPTIONS="-XX:SharedArchiveFile=app.jsa -XX:+UseSerialGC -XX:MaxRAMPercentage=50 -XX:TieredStopAtLevel=1 -Xss512k"
EXPOSE 8080
CMD ["java", "-jar", "player-auction.jar"]
