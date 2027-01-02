# Step 1: a big image with Maven and the JDK builds the app. It is thrown away afterwards.
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /src
COPY pom.xml .
COPY src ./src
# The cache keeps downloaded libraries between builds. Tests run in GitHub Actions, not here.
RUN --mount=type=cache,target=/root/.m2 mvn -B -q -Dmaven.test.skip=true package
# Splits the one big jar into our code (changes often) and the libraries (change rarely).
RUN java -Djarmode=tools -jar target/code2job-*.jar extract --destination /app && mv /app/code2job-*.jar /app/code2job.jar

# Step 2: a small image that can only run Java. This is what goes online.
FROM eclipse-temurin:25-jre
WORKDIR /app
# Not root, so a break-in can do less.
RUN useradd --system --uid 10001 code2job
COPY --from=build /app/lib ./lib
COPY --from=build /app/code2job.jar ./
USER 10001
# Use half of the container's memory for objects. Java needs the other half for itself.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=50 -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
# The image has no curl, so bash opens the connection itself.
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD ["bash", "-c", "exec 3<>/dev/tcp/127.0.0.1/${PORT:-8080} && printf 'GET /robots.txt HTTP/1.0\\r\\n\\r\\n' >&3 && head -n 1 <&3 | grep -q ' 200'"]
CMD ["java", "-jar", "code2job.jar"]
