FROM maven:3-eclipse-temurin-8@sha256:828a9894009a9f6b62389a1b9b830f5202ec0ec3c5e188da0b0ab2562567afb8 AS build

WORKDIR /build
COPY pom.xml ./
RUN mvn -B -ntp dependency:go-offline
COPY src/ ./src/
RUN mvn -B -ntp package -DskipTests

FROM eclipse-temurin:8-jre-alpine@sha256:92c08da6dd529a45c4f1a215460ba77f9c8e788df118d79c998963f0440af06f

RUN addgroup -S reversi && adduser -S -G reversi reversi \
    && mkdir -p /app/work \
    && chown -R reversi:reversi /app
WORKDIR /app/work
COPY --from=build --chown=reversi:reversi /build/target/reversispring-0.0.1-SNAPSHOT.jar /app/app.jar
USER reversi
ENV PORT=8080
EXPOSE 8080
CMD ["sh", "-c", "exec java -XX:MaxRAMPercentage=70.0 -XX:+UseSerialGC -Djava.io.tmpdir=/app/work -jar /app/app.jar --server.port=\"$PORT\""]
