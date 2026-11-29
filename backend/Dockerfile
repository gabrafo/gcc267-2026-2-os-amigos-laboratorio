# Etapa de build: compila o jar com o Maven Wrapper. Os testes rodam na CI, nao aqui: os de
# integracao precisam de Docker (Testcontainers), que nao esta disponivel dentro do build.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY mvnw pom.xml ./
COPY .mvn .mvn
# Baixa as dependencias numa camada propria, reaproveitada enquanto o pom.xml nao mudar.
RUN ./mvnw -B -q dependency:go-offline
COPY config config
COPY src src
RUN ./mvnw -B -q package -DskipTests

# Etapa final: so o JRE e o jar, rodando sem root.
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 laboratorio
COPY --from=build /app/target/*.jar app.jar
USER laboratorio
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
