# Serviço de pagamentos (Java)

Regras gerais em `/CLAUDE.md`. Aqui, só o que é específico deste serviço.

- Java 21 (LTS) + Spring Boot 3, Maven.
- Camadas: `api` (controllers e DTOs), `domain` (regras e entidades),
  `infra` (repositórios, mensageria). O domínio não depende de Spring.
- Persistência: Spring Data JPA + Flyway para migrações. Nunca alterar
  uma migração já aplicada; sempre criar uma nova.
- Dinheiro: `long` em centavos. Nada de `double` ou `float`.
- Testes: JUnit 5; testes de integração com Testcontainers (PostgreSQL
  e RabbitMQ reais, sem mocks de banco).
- Eventos publicados: `transacao.criada`. Eventos consumidos:
  `risco.avaliado`. Contratos documentados em `docs/arquitetura.md`.
- Zonas do desenvolvedor deste serviço: idempotência, ledger, máquina de
  estados, autorização.
