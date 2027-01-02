FROM eclipse-temurin:21-jdk-alpine AS compilador
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline
COPY src src
RUN ./mvnw -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=compilador /app/target/*.jar app.jar
RUN mkdir -p /app/fotos /app/correo-local
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
