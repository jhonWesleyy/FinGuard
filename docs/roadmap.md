# Roadmap do MVP

Ordem de implementação. Cada etapa vira um ou mais commits pequenos.
Decisões de arquitetura em [arquitetura.md](arquitetura.md) e em [adr/](adr).

- [ ] 1. Documentação: arquitetura, contratos de eventos, máquina de estados e ADRs iniciais.
  *(em revisão: ADRs 0001–0005 com status "proposta")*
- [x] 2. Pagamentos: esqueleto Spring Boot, Flyway, entidade de lojista, health check,
  Testcontainers, entrada no docker-compose e CI de pagamentos no GitHub Actions.
- [ ] 2b. Pagamentos: endpoint de cadastro de lojista (DTO validado e dígito verificador de
  CPF e CNPJ, inclusive o alfanumérico).
- [ ] 3. Pagamentos: cobrança com idempotência, máquina de estados e ledger de partidas
  dobradas com a taxa da plataforma (zonas do desenvolvedor). A taxa é um percentual único,
  configurável por variável de ambiente e validado na subida (*fail fast*), como as faixas
  de score.
- [ ] 4. Pagamentos: publicação de `transacao.criada` (via Transactional Outbox, se o
  [ADR-0004](adr/0004-transactional-outbox.md) for aceito). Troca a imagem do RabbitMQ para a
  4.x e persiste os dados dele em volume nomeado, com hostname fixo.
- [ ] 5. Risco: esqueleto FastAPI, consumo do evento, regras (zona do desenvolvedor) e
  publicação de `risco.avaliado`.
- [ ] 6. Pagamentos: consumo de `risco.avaliado`, transição de estado e tempo limite do
  [ADR-0005](adr/0005-fallback-quando-risco-nao-responde.md).
- [ ] 7. Autenticação JWT (zona do desenvolvedor).
- [ ] 8. Web: login, lista de transações, detalhe e fila de revisão.
- [ ] 9. Estender a CI para risco e web (a de pagamentos entra na etapa 2).

## Depois do MVP
Machine learning para detecção de anomalias, Kafka, Redis, testes de carga e métricas,
split de pagamento entre contas, Kubernetes, deploy em nuvem e pagamentos reais. Nada disso
entra antes do MVP estar completo.
