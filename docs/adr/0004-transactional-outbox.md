# ADR-0004: Consistência entre gravar no banco e publicar o evento (Transactional Outbox)

**Status:** proposta  
**Data:** 2026-12-19

## Contexto
Ao criar uma cobrança, pagamentos precisa fazer duas coisas: gravar a transação como PENDENTE
no PostgreSQL e publicar `transacao.criada` no RabbitMQ. São dois sistemas sem transação em
comum (o problema da escrita dupla):
- Se gravar e cair antes de publicar, a transação fica PENDENTE sem que o risco jamais a avalie.
- Se publicar antes do commit e o commit falhar, o risco avalia uma transação que não existe.

## Decisão
Recomendação: adotar o **Transactional Outbox com polling já no MVP**. Na mesma transação do
banco que grava a cobrança, gravar também uma linha na tabela `outbox` com o evento serializado.
Um job agendado lê as linhas não publicadas, publica no RabbitMQ (com publisher confirms) e as
marca como publicadas. A entrega é *at-least-once*, então os consumidores deduplicam por `eventId`.

## Alternativas consideradas
- Publicar logo depois do commit: simples, mas perde o evento se o processo cair entre os dois passos.
- Transação distribuída (2PC/XA): garante atomicidade, mas é complexa, pouco suportada pelo
  RabbitMQ e acopla a disponibilidade dos dois sistemas.
- CDC com Debezium lendo a outbox pelo WAL do PostgreSQL: menor latência e sem polling, mas
  acrescenta Kafka Connect/Debezium à infraestrutura, o que está fora do escopo do MVP.
- Deixar para o roadmap e contar só com o timeout do ADR-0005: o timeout evita aprovação às
  cegas, mas mandaria para revisão manual transações que o risco nem chegou a ver.

## Consequências
- Fica mais fácil: nenhuma cobrança gravada fica sem evento; a garantia vem da transação
  local do PostgreSQL, que já é usada.
- Fica mais difícil: mais uma tabela e um job; a entrega duplicada é possível, por isso a
  idempotência no consumidor passa a ser obrigatória; há uma pequena latência do polling.
- Revisitar: trocar polling por CDC se a latência ou a carga de polling virarem problema.
- Impacto no roadmap: se aceito, a etapa 4 passa a ser "publicação via outbox".
