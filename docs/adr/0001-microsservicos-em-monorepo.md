# ADR-0001: Microsserviços em monorepo

**Status:** proposta  
**Data:** 2026-12-19

## Contexto
O FinGuard tem três responsabilidades com necessidades diferentes: um núcleo transacional
que exige consistência forte (pagamentos), um motor de regras de risco que evolui em ritmo
próprio (risco) e um painel web. O projeto é de portfólio e precisa demonstrar arquitetura
distribuída, mas é mantido por uma pessoa só.

## Decisão
Três serviços independentes no mesmo repositório: `services/pagamentos` (Java 25, Spring
Boot 4.2), `services/risco` (Python, FastAPI) e `web` (Next.js, TypeScript). Cada serviço tem
o próprio PostgreSQL e nenhum acessa o banco de outro. Pagamentos e risco se comunicam de
forma assíncrona via RabbitMQ.

## Alternativas consideradas
- Monólito modular: mais simples de operar e testar, mas não demonstra comunicação entre
  serviços, contratos de eventos nem falhas parciais, que são o objetivo do projeto.
- Um repositório por serviço: isolamento total, mas obriga a sincronizar versões, CI e
  documentação entre repositórios, um custo alto para um mantenedor só.

## Consequências
- Fica mais fácil: mudanças que cruzam serviços (ex.: alterar um contrato de evento) cabem
  num único commit e num único PR; documentação e CI ficam em um só lugar.
- Fica mais difícil: a CI precisa construir e testar três stacks; a independência entre
  serviços depende de disciplina, já que o repositório não impede um acoplamento indevido.
- Revisitar: se algum serviço passar a ter ciclo de entrega próprio, avaliar separar o repositório.
