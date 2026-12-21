# Arquitetura

## Visão geral
O FinGuard tem três serviços em monorepo ([ADR-0001](adr/0001-microsservicos-em-monorepo.md)):

- **pagamentos** (Java 25, Spring Boot 4.2; [ADR-0006](adr/0006-java-25-spring-boot-4-2.md)):
  núcleo transacional. Lojistas, cobranças, ledger de partidas dobradas e estados da
  transação. É o dono da decisão final.
- **risco** (Python, FastAPI): motor de regras. Avalia cada transação e devolve um score de
  0 a 100 com motivos legíveis. Não decide nada sozinho.
- **web** (Next.js, TypeScript): painel do lojista e fila de revisão do analista.

Cada serviço tem o próprio PostgreSQL e nenhum acessa o banco de outro. Pagamentos e risco
se comunicam só por eventos no RabbitMQ ([ADR-0002](adr/0002-rabbitmq-em-vez-de-kafka.md)).

```mermaid
flowchart LR
    web["web<br/>Next.js"] -- "HTTP (JWT em cookie httpOnly)" --> pag["pagamentos<br/>Spring Boot"]
    pag --> pagdb[("PostgreSQL<br/>pagamentos")]
    pag -- "transacao.criada" --> mq{{"RabbitMQ"}}
    mq -- "transacao.criada" --> risco["risco<br/>FastAPI"]
    risco -- "risco.avaliado" --> mq
    mq -- "risco.avaliado" --> pag
    risco --> riscodb[("PostgreSQL<br/>risco")]
```

## Fluxo de uma cobrança
1. O lojista cria uma cobrança. Pagamentos grava a transação como **PENDENTE** e, na mesma
   transação do banco, registra o evento `transacao.criada` na outbox
   ([ADR-0004](adr/0004-transactional-outbox.md), em proposta).
2. O evento é publicado no RabbitMQ. O risco valida a mensagem, aplica as regras e publica
   `risco.avaliado` com o score e os motivos.
3. Pagamentos consome `risco.avaliado` e aplica as faixas de score:
   APROVADA, RECUSADA ou EM_REVISAO.
4. Se `risco.avaliado` não chegar em 30 s, a transação vai para **EM_REVISAO**: nunca é
   aprovada às cegas ([ADR-0005](adr/0005-fallback-quando-risco-nao-responde.md)).
5. Um analista revisa as transações EM_REVISAO pelo painel e as aprova ou recusa.

```mermaid
sequenceDiagram
    actor Lojista
    participant P as pagamentos
    participant MQ as RabbitMQ
    participant R as risco
    actor Analista

    Lojista->>P: cria cobrança
    P->>P: grava PENDENTE + evento na outbox (mesma transação)
    P->>MQ: publica transacao.criada
    MQ->>R: entrega transacao.criada
    R->>R: valida mensagem e aplica regras
    R->>MQ: publica risco.avaliado (score + motivos)
    alt resposta em até 30 s
        MQ->>P: entrega risco.avaliado
        P->>P: aplica faixas de score
        Note over P: APROVADA, RECUSADA ou EM_REVISAO
    else sem resposta em 30 s
        P->>P: PENDENTE → EM_REVISAO
    end
    Analista->>P: aprova ou recusa (só EM_REVISAO)
```

### Faixas de score
Pagamentos converte o score em decisão por faixas configuráveis. O risco só mede.

| Score | Decisão |
|---|---|
| 0–39 | APROVADA |
| 40–69 | EM_REVISAO |
| 70–100 | RECUSADA |

> Valores iniciais propostos, ainda sem base em dados. Ajustar quando as regras de risco existirem.

Os limites nunca ficam fixos no código: pagamentos os lê de variáveis de ambiente, com os
valores atuais como padrão.

| Variável | Padrão | Significado |
|---|---|---|
| `RISK_APPROVE_MAX_SCORE` | `39` | Score até este valor (inclusive): APROVADA |
| `RISK_REJECT_MIN_SCORE` | `70` | Score a partir deste valor (inclusive): RECUSADA |

O que fica entre os dois vai para EM_REVISAO. Pagamentos recusa subir se os valores forem
inválidos (fora de 0–100 ou `RISK_APPROVE_MAX_SCORE >= RISK_REJECT_MIN_SCORE`), para que uma
configuração errada nunca aprove transações em silêncio.

## Máquina de estados da transação
Esta seção é a especificação. A implementação é zona do desenvolvedor (ver `CLAUDE.md`).

```mermaid
stateDiagram-v2
    [*] --> PENDENTE: cobrança criada
    PENDENTE --> APROVADA: risco.avaliado, score na faixa de aprovação
    PENDENTE --> RECUSADA: risco.avaliado, score na faixa de recusa
    PENDENTE --> EM_REVISAO: risco.avaliado, score na faixa de revisão
    PENDENTE --> EM_REVISAO: sem resposta em 30 s
    EM_REVISAO --> APROVADA: analista aprova
    EM_REVISAO --> RECUSADA: analista recusa
    APROVADA --> [*]
    RECUSADA --> [*]
```

| De | Para | Gatilho | Quem dispara |
|---|---|---|---|
| (início) | PENDENTE | Cobrança criada | Lojista (via API) |
| PENDENTE | APROVADA | `risco.avaliado` com score na faixa de aprovação | Sistema (pagamentos) |
| PENDENTE | RECUSADA | `risco.avaliado` com score na faixa de recusa | Sistema (pagamentos) |
| PENDENTE | EM_REVISAO | `risco.avaliado` com score na faixa de revisão | Sistema (pagamentos) |
| PENDENTE | EM_REVISAO | Tempo limite de 30 s sem `risco.avaliado` | Sistema (pagamentos) |
| EM_REVISAO | APROVADA | Decisão manual | Analista (painel) |
| EM_REVISAO | RECUSADA | Decisão manual | Analista (painel) |

Regras:
- APROVADA e RECUSADA são finais. Qualquer outra transição é rejeitada.
- Um `risco.avaliado` repetido (mesmo `eventId`) ou atrasado (a transação já saiu de
  PENDENTE) não muda o estado: é registrado e ignorado.

## Contratos de eventos
Regras comuns aos dois eventos:
- JSON em UTF-8, nomes de campos em camelCase, datas em ISO 8601 UTC.
- Valores monetários em centavos inteiros ([ADR-0003](adr/0003-valores-monetarios-em-centavos.md)).
- Nenhum dado pessoal (documento, nome, e-mail, cartão) trafega nos eventos (LGPD).
- O consumidor valida o payload contra o schema antes de qualquer uso; mensagem inválida vai
  para a DLQ.
- A entrega é *at-least-once*: o consumidor deduplica por `eventId`.

### transacao.criada
Publicado por pagamentos, consumido por risco.

| Campo | Tipo | Descrição |
|---|---|---|
| `eventId` | string (UUID) | Identificador único do evento, usado para deduplicação |
| `schemaVersion` | integer | Versão maior do contrato (hoje `1`) |
| `occurredAt` | string (ISO 8601 UTC) | Quando a transação foi criada |
| `transactionId` | string (UUID) | Transação avaliada |
| `merchantId` | string (UUID) | Lojista dono da transação |
| `amountCents` | integer (> 0) | Valor em centavos |
| `currency` | string (ISO 4217) | Moeda, hoje sempre `"BRL"` |

```json
{
  "eventId": "6f1c2a8e-4b3d-4f6a-9c2e-1a7b8d9e0f12",
  "schemaVersion": 1,
  "occurredAt": "2026-12-19T14:30:00Z",
  "transactionId": "b2e4f6a8-1c3d-4e5f-8a9b-0c1d2e3f4a5b",
  "merchantId": "9a8b7c6d-5e4f-4a3b-8c2d-1e0f9a8b7c6d",
  "amountCents": 15990,
  "currency": "BRL"
}
```

### risco.avaliado
Publicado por risco, consumido por pagamentos.

| Campo | Tipo | Descrição |
|---|---|---|
| `eventId` | string (UUID) | Identificador único do evento |
| `schemaVersion` | integer | Versão maior do contrato (hoje `1`) |
| `occurredAt` | string (ISO 8601 UTC) | Quando a avaliação terminou |
| `transactionId` | string (UUID) | Transação avaliada |
| `score` | integer (0–100) | Quanto maior, mais arriscada |
| `reasons` | array de `{code, description}` | Motivos legíveis que levaram ao score; pode ser vazio |

```json
{
  "eventId": "0d9c8b7a-6f5e-4d3c-9b2a-1f0e9d8c7b6a",
  "schemaVersion": 1,
  "occurredAt": "2026-12-19T14:30:01Z",
  "transactionId": "b2e4f6a8-1c3d-4e5f-8a9b-0c1d2e3f4a5b",
  "score": 55,
  "reasons": [
    { "code": "EXEMPLO_REGRA", "description": "Exemplo de motivo legível" }
  ]
}
```

> Os códigos de motivo dependem das regras de risco, que ainda não foram definidas.

### Versionamento
- **Mudança aditiva** (campo novo opcional): mantém o `schemaVersion`. O consumidor ignora
  campos que não conhece.
- **Mudança incompatível** (remover ou renomear campo, mudar tipo ou significado): incrementa o
  `schemaVersion` e publica numa nova routing key (ex.: `transacao.criada.v2`), em paralelo
  com a antiga, até todos os consumidores migrarem.

## Segurança
Resumo. As regras completas, usadas também na revisão automática, estão em
[`.claude/claude-security-guidance.md`](../.claude/claude-security-guidance.md).

- **Dinheiro:** centavos inteiros no armazenamento e no transporte; `BigDecimal` só em
  cálculo intermediário com arredondamento explícito.
- **Banco:** consultas sempre parametrizadas.
- **Segredos:** nenhum no código; tudo por variável de ambiente (`.env.example` só com valores fictícios).
- **Logs (LGPD):** nunca registrar token, senha, CPF/CNPJ, cartão ou payload completo; usar IDs internos.
- **Entrada:** todo corpo HTTP e toda mensagem da fila são validados antes do uso; mensagem inválida vai para a DLQ.
- **Autorização:** um lojista só acessa as próprias transações (proteção contra IDOR); só o
  analista decide transações EM_REVISAO.
- **Front-end:** token de acesso só em cookie `httpOnly`, `Secure`, `SameSite`; nunca em `localStorage`.
