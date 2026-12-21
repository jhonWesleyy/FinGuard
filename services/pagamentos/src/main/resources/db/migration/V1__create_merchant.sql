-- Lojistas. Migração aplicada nunca é editada: qualquer mudança vira uma V2, V3...
-- Constraints com nome: o erro do banco diz qual regra falhou, e os testes conferem pelo nome.
CREATE TABLE merchant (
    id         UUID         NOT NULL,
    -- Lock otimista do JPA; também faz o save() de um lojista novo ser INSERT, nunca merge (ADR-0007).
    version    BIGINT       NOT NULL,
    -- Mesmo limite de Merchant.NAME_MAX_LENGTH (tamanho da razão social na Receita Federal).
    name       VARCHAR(150) NOT NULL,
    -- CPF (11 dígitos) ou CNPJ (12 caracteres alfanuméricos + 2 dígitos verificadores), sem
    -- pontuação e em maiúsculas. O CNPJ alfanumérico existe desde julho de 2026 e convive com o numérico.
    document   VARCHAR(14)  NOT NULL,
    -- Preenchido pela aplicação (Clock injetado), sem DEFAULT: um INSERT sem a data falha.
    created_at TIMESTAMPTZ  NOT NULL,
    CONSTRAINT merchant_pk PRIMARY KEY (id),
    CONSTRAINT merchant_document_uk UNIQUE (document),
    -- Repete a validação do domínio como segunda barreira, inclusive contra dados gravados fora
    -- da aplicação. O dígito verificador fica só na aplicação (etapa 2b).
    CONSTRAINT merchant_document_ck CHECK (document ~ '^([0-9]{11}|[0-9A-Z]{12}[0-9]{2})$')
);
