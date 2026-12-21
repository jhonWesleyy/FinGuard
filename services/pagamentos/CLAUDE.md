# Serviço de pagamentos (Java)

Regras gerais em `/CLAUDE.md`. Aqui, só o que é específico deste serviço.

- Java 25 (LTS) + Spring Boot 4.2, Maven ([ADR-0006](../../docs/adr/0006-java-25-spring-boot-4-2.md)).
- Camadas: `api` (controllers e DTOs), `domain` (regras e entidades),
  `infra` (repositórios, mensageria). O domínio não importa `org.springframework.*` nem
  `org.hibernate.*`; anotações `jakarta.persistence` são permitidas
  ([ADR-0007](../../docs/adr/0007-jpa-no-dominio.md)).
- Repositórios: a interface (porta) fica em `domain`; em `infra`,
  `SpringData<X>Repository extends JpaRepository<X, UUID>, <X>Repository`.
- Persistência: Spring Data JPA + Flyway para migrações. Nunca alterar
  uma migração já aplicada; sempre criar uma nova.
- Dinheiro: `long` em centavos. Nada de `double` ou `float`.
- Testes: JUnit 5; testes de integração com Testcontainers (PostgreSQL
  e RabbitMQ reais, sem mocks de banco).
- Eventos publicados: `transacao.criada`. Eventos consumidos:
  `risco.avaliado`. Contratos documentados em `docs/arquitetura.md`.
- Zonas do desenvolvedor deste serviço: idempotência, ledger, máquina de
  estados, autorização.
