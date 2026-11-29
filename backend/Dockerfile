# Uma imagem por servico, a partir do mesmo Dockerfile: docker build --build-arg SERVICO=reserva backend
# Etapa de build: compila o modulo do servico (e os de que ele depende) com o Maven Wrapper. Os testes
# rodam na CI, nao aqui: os de integracao precisam de Docker (Testcontainers).
FROM eclipse-temurin:21-jdk AS build
ARG SERVICO
WORKDIR /app
COPY . .
# O cache do repositorio Maven sobrevive entre builds e entre servicos.
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q -pl "${SERVICO}" -am package -DskipTests

# Etapa final: so o JRE e o jar, rodando sem root.
FROM eclipse-temurin:21-jre
ARG SERVICO
WORKDIR /app
RUN useradd --system --uid 10001 laboratorio
COPY --from=build /app/${SERVICO}/target/${SERVICO}.jar app.jar
USER laboratorio
# Heap limitada: varios servicos dividem a mesma maquina (ADR 0006).
ENV JAVA_OPTS="-Xmx256m"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
