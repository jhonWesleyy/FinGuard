# FinGuard — regras de segurança do projeto

Plataforma de pagamentos (portfólio) em monorepo:
- `services/pagamentos`: Java + Spring Boot, PostgreSQL. Lojistas, cobranças, ledger, estados da transação.
- `services/risco`: Python + FastAPI. Consome `transacao.criada` do RabbitMQ e publica `risco.avaliado`.
- `web`: Next.js + TypeScript. Painel do lojista e revisão manual.

Fluxo: cobrança criada → PENDENTE → `transacao.criada` → score de risco → `risco.avaliado` →
APROVADA, RECUSADA ou EM_REVISAO. Mensagens da fila são entrada externa, não dado confiável.

## Valores monetários
- Armazenamento e transporte (colunas do banco, entidades, DTOs, payloads da fila, JSON da API)
  sempre em centavos inteiros: `long`/`Long` no Java, `int` no Python, `number` inteiro no TS.
- `float`, `double`, `Float`, `Double` e `float` do Python para dinheiro são erro: sinalize.
- `BigDecimal` é PERMITIDO em cálculos intermediários com arredondamento explícito
  (percentuais, taxas, rateios), desde que o resultado volte para centavos `long` com
  `RoundingMode` definido antes de ser gravado ou transportado. Não sinalize esse uso.
  Sinalize `BigDecimal` apenas se ele for persistido ou transportado no lugar dos centavos.

## Banco de dados
- Toda consulta é parametrizada: Spring Data/JPA com parâmetros nomeados, `PreparedStatement`,
  ou parâmetros do driver no Python. Concatenar ou interpolar entrada em SQL/JPQL é injeção.

## Segredos
- Nenhum segredo no código, em testes, no `docker-compose.yml` ou em arquivos de configuração
  versionados. Tudo vem de variáveis de ambiente; `.env.example` só tem valores fictícios.

## Logs e LGPD
- Nunca logar token JWT, senha, hash de senha, CPF, CNPJ, dados de cartão, e-mail ou
  documento do lojista, nem o payload completo de requisições ou mensagens que os contenham.
  Use IDs internos para correlação.

## Validação de entrada
- Todo corpo HTTP é validado (`@Valid` + Bean Validation no Java, modelos Pydantic no FastAPI).
- Toda mensagem consumida da fila (`transacao.criada`, `risco.avaliado`) é validada contra um
  schema antes de qualquer uso: campos obrigatórios, tipos, valor em centavos positivo,
  status dentro do conjunto conhecido. Mensagem inválida vai para DLQ, sem logar o conteúdo sensível.
- Autorização: um lojista só acessa cobranças e transações do próprio `merchantId` (IDOR).

## Front-end
- O token de acesso nunca vai para `localStorage` nem `sessionStorage` (exposto a XSS);
  só cookie `httpOnly`, `Secure`, `SameSite`.
