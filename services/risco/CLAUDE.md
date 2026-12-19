# Motor de risco (Python)

Regras gerais em `/CLAUDE.md`. Aqui, só o que é específico deste serviço.

- Python 3.12+, FastAPI, Pydantic v2, gerenciador de dependências `uv`.
- Tipagem completa; checagem com `mypy` e lint com `ruff`.
- Testes com `pytest`.
- Consome `transacao.criada`, publica `risco.avaliado` com score (0–100)
  e lista de motivos legíveis.
- Toda mensagem recebida é validada por um modelo Pydantic antes de
  qualquer processamento; mensagens inválidas vão para uma fila de erro,
  nunca são descartadas em silêncio.
- Cada regra de risco é uma função pura e isolada, testável sozinha.
- Zona do desenvolvedor deste serviço: as regras e o cálculo do score.
