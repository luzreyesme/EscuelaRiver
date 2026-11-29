# Construye y ejecuta la app (para Render, Railway, Fly.io, etc.)
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app
COPY . .
RUN chmod +x mvnw && ./mvnw -q -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
# Carpeta de la base de datos: móntele un disco persistente para no perder datos
ENV DB_DIR=/data
VOLUME /data
EXPOSE 8086
CMD ["java", "-jar", "app.jar"]
