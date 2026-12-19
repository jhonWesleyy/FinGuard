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
<!-- Preencher quando o primeiro serviço estiver de pé -->

## Roadmap
- [ ] MVP: cobranças, ledger, motor de regras, painel
- [ ] Modelo de detecção de anomalias
- [ ] Cache com Redis
- [ ] Testes de carga e métricas
- [ ] Deploy em nuvem
