# ADR-0005: O que acontece quando o motor de risco não responde

**Status:** proposta  
**Data:** 2026-12-19

## Contexto
Toda cobrança começa PENDENTE e espera `risco.avaliado`. O motor de risco pode estar fora do
ar, lento, ou a mensagem pode ter ido para a DLQ. Requisito já decidido: uma transação nunca
pode ser aprovada às cegas. Ao mesmo tempo, o lojista não pode esperar indefinidamente.

## Decisão
Se `risco.avaliado` não chegar em **30 segundos** depois da criação, pagamentos move a
transação de PENDENTE para **EM_REVISAO**, e um analista decide pelo painel. O tempo limite
fica configurável por variável de ambiente (`RISK_EVALUATION_TIMEOUT_SECONDS`, padrão 30).
Um `risco.avaliado` que chegue depois disso não muda o estado: fica registrado (pode ajudar o
analista), mas a decisão continua com o humano.

Quando a resposta chega a tempo, pagamentos converte o score em decisão por faixas. Os limites
ficam em variáveis de ambiente de pagamentos, nunca fixos no código: `RISK_APPROVE_MAX_SCORE`
(padrão 39) e `RISK_REJECT_MIN_SCORE` (padrão 70). São valores provisórios, e pagamentos não
sobe com uma configuração inválida (ver `docs/arquitetura.md`, "Faixas de score").

## Alternativas consideradas
- Recusar automaticamente: é o mais seguro contra fraude, mas recusa clientes legítimos sempre
  que o motor de risco cair.
- Manter PENDENTE e reenviar o evento algumas vezes antes de ir para revisão: tem mais partes
  móveis, e a reentrega já é coberta pelo broker e pela outbox (ADR-0004).
- Aprovar por padrão: descartado pelo requisito.

## Consequências
- Fica mais fácil: o comportamento em falha é previsível e seguro; nenhuma transação fica PENDENTE para sempre.
- Fica mais difícil: uma queda do motor de risco enche a fila de revisão manual; é preciso um
  job (ou uma verificação agendada) que encontre as PENDENTE vencidas.
- Revisitar: o valor de 30 s depois de medir a latência real do motor de risco.
