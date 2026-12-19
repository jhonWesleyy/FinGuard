# ADR-0003: Valores monetários em centavos (long)

**Status:** proposta  
**Data:** 2026-12-19

## Contexto
Ponto flutuante binário (`float`, `double`) não representa exatamente valores como 0,10,
e os erros de arredondamento se acumulam em somas e no ledger. Ao mesmo tempo, alguns
cálculos (percentuais de taxa, rateios) precisam de casas decimais antes do resultado final.

## Decisão
Armazenamento e transporte (banco, entidades, DTOs, eventos da fila, API) sempre em centavos
inteiros: `long` no Java, `int` no Python, número inteiro no JSON (`amountCents`). `BigDecimal`
é permitido só em cálculos intermediários, com `RoundingMode` explícito, e o resultado volta
para centavos `long` antes de ser gravado ou transportado.

## Alternativas consideradas
- `BigDecimal` em todo lugar: é exato, mas pesa em todas as camadas, exige cuidado com escala
  na comparação (`equals` × `compareTo`) e não tem equivalente direto no JSON.
- `double`: simples, mas incorreto para dinheiro.

## Consequências
- Fica mais fácil: soma e comparação são aritmética inteira exata; o contrato JSON fica sem ambiguidade.
- Fica mais difícil: formatação para exibição e conversão de entrada (ex.: "R$ 10,50" → 1050)
  precisam ficar centralizadas; cálculos percentuais exigem uma conversão explícita.
- A regra é verificada pelo security-guidance (`.claude/security-patterns.json`, regra
  `money-float-java`), que não acusa `BigDecimal`.
