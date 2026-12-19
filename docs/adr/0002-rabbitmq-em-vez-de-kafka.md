# ADR-0002: RabbitMQ em vez de Kafka no MVP

**Status:** proposta  
**Data:** 2026-12-19

## Contexto
Pagamentos e risco trocam dois eventos (`transacao.criada` e `risco.avaliado`), com volume
baixo e entrega ponto a ponto entre dois serviços. O MVP precisa de entrega confiável,
reentrega em caso de falha e fila de mensagens inválidas (DLQ), rodando localmente com
Docker Compose.

## Decisão
Usar RabbitMQ como broker no MVP. Kafka fica no roadmap, depois do MVP.

## Alternativas consideradas
- Kafka: log persistente com replay e alto volume, mas a operação é mais pesada (tópicos,
  partições, consumer groups) e o replay não é requisito do MVP.
- Chamada HTTP síncrona entre pagamentos e risco: mais simples, mas acopla a disponibilidade
  de pagamentos à do risco e não demonstra comunicação assíncrona.

## Consequências
- Fica mais fácil: ack/nack, reentrega e DLQ vêm prontos; a imagem com painel de gerenciamento
  ajuda a depurar localmente.
- Fica mais difícil: não há replay de eventos antigos; uma mensagem confirmada (ack) sai da fila.
- Revisitar: se surgir necessidade de reprocessar histórico ou de vários consumidores
  independentes do mesmo evento, reavaliar Kafka.
