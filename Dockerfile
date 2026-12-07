# syntax=docker/dockerfile:1

# ---------- Etapa 1: compilación ----------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
# Defensa contra saltos de línea CRLF (Windows) y permiso de ejecución
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw
# Descarga dependencias en una capa propia: solo se rehace si cambia el pom.xml
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -ntp dependency:go-offline
COPY src/ src/
# Los tests corren en CI antes de construir la imagen
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -ntp -DskipTests package \
 && java -Djarmode=tools -jar target/*.jar extract --destination target/extracted

# ---------- Etapa 2: ejecución ----------
FROM eclipse-temurin:21-jre-alpine AS runtime
LABEL org.opencontainers.image.source="https://github.com/JoanaCA/api-bazar" \
      org.opencontainers.image.title="api-bazar"
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
# Dependencias (cambian poco) y aplicación (cambia siempre) en capas separadas
COPY --from=build /workspace/target/extracted/lib/ ./lib/
COPY --from=build /workspace/target/extracted/*.jar ./app.jar
USER app
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
HEALTHCHECK --interval=15s --timeout=3s --start-period=40s --retries=5 \
  CMD wget -qO- http://localhost:8080/actuator/health/readiness | grep -q '"status":"UP"' || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
