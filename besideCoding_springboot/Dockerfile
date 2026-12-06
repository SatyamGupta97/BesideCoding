# Stage 1: build the jar
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
# Dependencies first: this layer is cached until pom.xml changes, so code-only rebuilds are fast.
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B clean package -DskipTests

# Stage 2: slim runtime
FROM eclipse-temurin:17-jre
# Run as an unprivileged user, not root: a compromised app gets no root inside the container.
RUN groupadd --system app && useradd --system --gid app --no-create-home --home-dir /app app
WORKDIR /app
COPY --from=build --chown=app:app /app/target/besideCoding-0.0.1-SNAPSHOT.jar app.jar
USER app
EXPOSE 8080
# JVM flags, overridable per host (e.g. JAVA_OPTS on Render's 512 MB free instance).
# The heap is sized from the container's memory limit instead of the host's.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"
# exec makes java PID 1, so it receives the stop signal directly and shuts down cleanly.
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
