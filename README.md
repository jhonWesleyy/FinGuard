# FinGuard

Plataforma de pagamentos para pequenos lojistas com análise de risco
antifraude em tempo real, construída com arquitetura de microsserviços
orientada a eventos.

> Em construção.

## Stack
- **Pagamentos:** Java, Spring Boot, PostgreSQL
- **Motor de risco:** Python, FastAPI
- **Painel:** Next.js, TypeScript
- **Infraestrutura:** RabbitMQ, Docker Compose, GitHub Actions

## Arquitetura
Veja [docs/arquitetura.md](docs/arquitetura.md) e as decisões registradas
em [docs/adr](docs/adr).

## Como rodar

Pré-requisitos: Docker com Compose e, para rodar os testes, JDK 25. Com o
[SDKMAN!](https://sdkman.io), o `.sdkmanrc` do serviço fixa a versão:

```bash
cd services/pagamentos && sdk env install && cd ../..
```

Subir o ambiente:

```bash
cp .env.example .env   # troque as senhas
docker compose up -d --build
```

Parar o ambiente:

```bash
docker compose down      # preserva os dados dos bancos (volumes nomeados)
docker compose down -v   # apaga também os dados dos bancos
```

Conferir a saúde:

```bash
docker compose ps      # pagamentos e pagamentos-db como "healthy"
curl -i http://127.0.0.1:8080/actuator/health/readiness
```

Rodar os testes do serviço de pagamentos (os de integração precisam do Docker):

```bash
cd services/pagamentos
sdk env
./mvnw verify
```

## Roadmap
Veja [docs/roadmap.md](docs/roadmap.md).

## Licença
Copyright (c) 2026 Jhonatta Wesley. Todos os direitos reservados. O código está
público para consulta e pode ser executado localmente para fins de avaliação;
veja [LICENSE](LICENSE).
