# ---- Etapa 1: compila o projeto -------------------------------------------------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
# Copia só o pom primeiro: a camada de dependências fica em cache enquanto o pom não mudar.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package && mv target/agenciaJava-*.jar /build/app.jar

# ---- Etapa 2: imagem final, só com o JRE -----------------------------------------
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S agencia && adduser -S agencia -G agencia && mkdir /dados && chown agencia:agencia /dados
COPY --from=build /build/app.jar app.jar
USER agencia
ENV DATA_DIR=/dados \
    SPRING_PROFILES_ACTIVE=docker \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
VOLUME /dados
# Forma "exec": o processo Java é o PID 1 e recebe os sinais do Docker diretamente.
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
