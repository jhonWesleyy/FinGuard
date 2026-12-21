package com.finguard.payments.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Lojista que recebe pagamentos pela plataforma.
 * As restrições que o JPA impõe a esta classe estão explicadas no ADR-0007.
 */
@Entity
@Table(name = "merchant")
public class Merchant {

    public static final int NAME_MAX_LENGTH = 150;

    // Mesma regra do CHECK merchant_document_ck da V1: CPF com 11 dígitos, ou CNPJ com
    // 12 caracteres alfanuméricos e 2 dígitos verificadores. Se mudar aqui, muda lá (nova migração).
    private static final Pattern DOCUMENT_PATTERN = Pattern.compile("^([0-9]{11}|[0-9A-Z]{12}[0-9]{2})$");
    private static final Pattern DOCUMENT_FORMATTING = Pattern.compile("[./-]");

    @Id
    private UUID id;

    @Version
    private Long version;

    @Column(nullable = false, length = NAME_MAX_LENGTH)
    private String name;

    @Column(nullable = false, length = 14)
    private String document;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** Só para o JPA, que preenche os campos a partir de uma linha já validada pelo banco. */
    protected Merchant() {
    }

    public Merchant(String name, String document, Instant createdAt) {
        // UUID gerado aqui, e não pelo banco: o objeto já nasce com identidade, então
        // equals/hashCode valem antes e depois do persist.
        this.id = UUID.randomUUID();
        this.name = validName(name);
        this.document = normalizedDocument(document);
        if (createdAt == null) {
            throw new IllegalArgumentException("createdAt is required");
        }
        // O PostgreSQL guarda microssegundos. Sem truncar, o valor lido do banco seria
        // diferente do valor em memória quando o relógio tiver nanossegundos.
        this.createdAt = createdAt.truncatedTo(ChronoUnit.MICROS);
    }

    private static String validName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name is required");
        }
        String trimmed = name.strip();
        if (trimmed.length() > NAME_MAX_LENGTH) {
            throw new IllegalArgumentException("name must have at most " + NAME_MAX_LENGTH + " characters");
        }
        return trimmed;
    }

    private static String normalizedDocument(String document) {
        if (document == null) {
            throw new IllegalArgumentException("document is required");
        }
        String normalized = DOCUMENT_FORMATTING.matcher(document.strip()).replaceAll("").toUpperCase(Locale.ROOT);
        if (!DOCUMENT_PATTERN.matcher(normalized).matches()) {
            // A mensagem não repete o valor recebido: CPF é dado pessoal (LGPD), e exceções
            // costumam acabar em logs e respostas de erro.
            throw new IllegalArgumentException("document must be a CPF (11 digits) or a CNPJ (14 characters)");
        }
        return normalized;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDocument() {
        return document;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    // Igualdade só pelo id, que existe desde o construtor e nunca muda. getId() em vez de
    // other.id: se "other" for um proxy lazy do Hibernate, o campo dele está vazio e só o
    // getter carrega o valor real.
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Merchant other)) {
            return false;
        }
        return id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    // Só o id: o documento é dado pessoal quando é CPF, e o nome de um lojista pessoa física
    // também é (LGPD). toString aparece em logs e mensagens de erro sem ninguém perceber.
    @Override
    public String toString() {
        return "Merchant[id=" + id + "]";
    }
}
