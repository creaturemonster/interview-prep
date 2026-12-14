# Build stage: the Maven image is version-pinned (no apt-get install of an
# unpinned Maven), and the wrapper files are copied so the build uses the
# project's own Maven version.
FROM maven:3.9.9-eclipse-temurin-25 AS build
WORKDIR /app

# Dependency layer first: pom + wrapper only, so editing source code does not
# re-download the world. This layer is cached until pom.xml changes.
COPY pom.xml ./
COPY .mvn ./.mvn
COPY mvnw ./
RUN ./mvnw -B -q dependency:go-offline

# Sources next; tests RUN during the image build (no -DskipTests), so a failing
# test fails the image.
COPY src ./src
RUN ./mvnw -B package

# Runtime stage: no build tools, no sources, no secrets.
FROM eclipse-temurin:25-jre
WORKDIR /app

# Run as a non-root user.
RUN groupadd --system app && useradd --system --gid app --home /app app
COPY --from=build /app/target/*.jar app.jar
USER app

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
