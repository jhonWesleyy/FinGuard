# syntax=docker/dockerfile:1

# ---- build: compila e separa o jar em camadas ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /build

# Sem unzip, o mvnw baixa o .tar.gz do Maven e o confere contra o SHA-256 do .zip
# (maven-wrapper.properties), e o build falha. O unzip fica só neste stage: não vai para o runtime.
RUN apt-get update \
    && apt-get install -y --no-install-recommends unzip \
    && rm -rf /var/lib/apt/lists/*

# Só o que define as dependências entra antes do go-offline: enquanto o pom.xml não mudar,
# o Docker reaproveita esta camada e um build depois de mexer no código não baixa tudo de novo.
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN ./mvnw -B -ntp dependency:go-offline

COPY src src
# -DskipTests: os testes de integração usam Testcontainers, que precisa de um Docker que o build da
# imagem não tem. Os testes rodam no `./mvnw verify` local e na CI, antes da imagem.
RUN ./mvnw -B -ntp package -DskipTests \
    && cp target/payments-*.jar app.jar \
    && java -Djarmode=tools -jar app.jar extract --layers --destination extracted

# ---- runtime: só JRE e o jar em camadas ----
FROM eclipse-temurin:25-jre

# Usuário de sistema com UID fixo e sem shell de login: se o processo for comprometido, não roda
# como root no contêiner. UID fixo (fora da faixa do usuário "ubuntu", 1000) permite dar permissão
# a volumes de forma previsível.
RUN useradd --system --uid 10001 --no-create-home --shell /usr/sbin/nologin app

WORKDIR /app

# Ordem da que muda menos para a que muda mais: uma alteração no código só refaz a última camada,
# e as ~80 dependências continuam em cache. Neste formato (extract sem --launcher), spring-boot-loader
# e snapshot-dependencies saem vazias; ficam aqui para a ordem não mudar quando passarem a ter conteúdo.
COPY --from=build /build/extracted/dependencies/ ./
COPY --from=build /build/extracted/spring-boot-loader/ ./
COPY --from=build /build/extracted/snapshot-dependencies/ ./
COPY --from=build /build/extracted/application/ ./

USER 10001
EXPOSE 8080

# Executa /app/app.jar, um jar "fino" só com as classes do serviço: o MANIFEST dele lista as
# dependências em /app/lib/ (Class-Path), então não é preciso o JarLauncher do Spring Boot.
# MaxRAMPercentage=75: o heap acompanha o limite de memória do contêiner, com folga para a memória
# fora do heap. ExitOnOutOfMemoryError: sem memória, o processo morre e o Docker o reinicia, em vez
# de seguir respondendo com a JVM num estado imprevisível.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError", "-jar", "app.jar"]
