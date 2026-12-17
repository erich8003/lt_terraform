# Imagen de un servicio Java. Contexto de construcción: directorio services/ (con los JAR ya compilados).
#   docker build -f services/Dockerfile --build-arg MODULE=auth -t lt/auth:local services
FROM eclipse-temurin:21-jre-alpine

ARG MODULE
# Agente OpenTelemetry (solo trazas). Se activa únicamente si OTEL_EXPORTER_OTLP_ENDPOINT está definido.
RUN mkdir -m 755 /opt/otel
ADD --chmod=644 https://github.com/open-telemetry/opentelemetry-java-instrumentation/releases/download/v2.34.0/opentelemetry-javaagent.jar /opt/otel/agent.jar

RUN addgroup -g 10001 app && adduser -D -u 10001 -G app -H -s /sbin/nologin app
COPY ${MODULE}/target/${MODULE}.jar /app/app.jar

USER 10001:10001
WORKDIR /app
EXPOSE 8000
ENTRYPOINT ["sh", "-c", "if [ -n \"$OTEL_EXPORTER_OTLP_ENDPOINT\" ]; then export JAVA_TOOL_OPTIONS=\"-javaagent:/opt/otel/agent.jar\" OTEL_METRICS_EXPORTER=none OTEL_LOGS_EXPORTER=none OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf OTEL_SERVICE_NAME=${SERVICE_NAME:-app}; fi; exec java -XX:MaxRAMPercentage=70 -XX:+ExitOnOutOfMemoryError -jar /app/app.jar"]
