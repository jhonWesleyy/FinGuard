package com.finguard.payments.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

class MerchantTest {

    private static final Instant NOW = Instant.parse("2026-12-21T14:30:00Z");
    private static final String CPF = "12345678909";

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            // CPF com e sem pontuação
            "123.456.789-09,     12345678909",
            "12345678909,        12345678909",
            // CNPJ numérico (formato anterior a julho de 2026)
            "11.222.333/0001-81, 11222333000181",
            // CNPJ alfanumérico: letras nas 12 primeiras posições, DV sempre numérico
            "12.ABC.345/01DE-35, 12ABC34501DE35",
            // Minúsculas viram maiúsculas: o banco só aceita maiúsculas e o UNIQUE não pode
            // tratar "12abc..." e "12ABC..." como lojistas diferentes
            "12.abc.345/01de-35, 12ABC34501DE35",
            "'  12ABC34501DE35 ', 12ABC34501DE35"
    })
    void acceptsCpfAndBothCnpjFormatsAndStoresThemNormalized(String input, String expected) {
        Merchant merchant = new Merchant("Loja Exemplo", input, NOW);

        assertThat(merchant.getDocument()).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "1234567890",       // 10 dígitos
            "1234567890123",    // 13 caracteres
            "123456789012345",  // 15 caracteres
            "1234567890A",      // CPF não tem letra
            "12ABC34501DE3X",   // letra no dígito verificador do CNPJ
            "12ABC34501DE3$",   // caractere fora de [0-9A-Z]
            "12ÁBC34501DE35",   // letra acentuada não é alfanumérico do CNPJ
            "   "
    })
    void rejectsInvalidDocuments(String document) {
        assertThatThrownBy(() -> new Merchant("Loja Exemplo", document, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullDocument() {
        assertThatThrownBy(() -> new Merchant("Loja Exemplo", null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // LGPD: exceções vão parar em logs; a mensagem não pode repetir o documento recebido.
    @Test
    void errorMessageDoesNotRepeatTheDocument() {
        String almostCpf = "1234567890";

        assertThatThrownBy(() -> new Merchant("Loja Exemplo", almostCpf, NOW))
                .message()
                .doesNotContain(almostCpf);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsMissingName(String name) {
        assertThatThrownBy(() -> new Merchant(name, CPF, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // O limite é o mesmo da coluna VARCHAR(150): aceitar 151 aqui viraria erro de banco depois.
    @Test
    void acceptsNameAtTheLimitAndRejectsOneCharacterMore() {
        String atLimit = "a".repeat(Merchant.NAME_MAX_LENGTH);

        assertThat(new Merchant(atLimit, CPF, NOW).getName()).hasSize(Merchant.NAME_MAX_LENGTH);
        assertThatThrownBy(() -> new Merchant(atLimit + "a", CPF, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // O limite vale para o nome já sem espaços nas pontas, que é o que vai para o banco.
    @Test
    void stripsNameBeforeValidatingLength() {
        String atLimitWithSpaces = "  " + "a".repeat(Merchant.NAME_MAX_LENGTH) + "  ";

        assertThat(new Merchant(atLimitWithSpaces, CPF, NOW).getName()).hasSize(Merchant.NAME_MAX_LENGTH);
    }

    @Test
    void rejectsNullCreatedAt() {
        assertThatThrownBy(() -> new Merchant("Loja Exemplo", CPF, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // O PostgreSQL guarda microssegundos; truncar na criação evita que o valor em memória
    // e o valor lido do banco sejam diferentes.
    @Test
    void truncatesCreatedAtToMicroseconds() {
        Instant withNanos = Instant.parse("2026-12-21T14:30:00.123456789Z");

        Merchant merchant = new Merchant("Loja Exemplo", CPF, withNanos);

        assertThat(merchant.getCreatedAt()).isEqualTo(Instant.parse("2026-12-21T14:30:00.123456Z"));
    }

    @Test
    void generatesAnIdOnCreation() {
        assertThat(new Merchant("Loja Exemplo", CPF, NOW).getId()).isNotNull();
    }

    // LGPD: toString aparece em logs sem ninguém perceber; só o id é seguro.
    @Test
    void toStringDoesNotExposeDocumentOrName() {
        Merchant merchant = new Merchant("Maria da Silva", CPF, NOW);

        assertThat(merchant.toString())
                .contains(merchant.getId().toString())
                .doesNotContain(CPF)
                .doesNotContain("Maria");
    }

    // Igualdade é identidade: mesmo id = mesmo lojista, mesmo que os outros campos difiram.
    // O id é copiado por reflexão porque o domínio não oferece construtor que receba id.
    @Test
    void merchantsWithTheSameIdAreEqualAndHaveTheSameHashCode() {
        Merchant original = new Merchant("Loja A", CPF, NOW);
        Merchant sameId = new Merchant("Loja B", "11222333000181", NOW);
        ReflectionTestUtils.setField(sameId, "id", original.getId());

        assertThat(sameId).isEqualTo(original);
        assertThat(sameId.hashCode()).isEqualTo(original.hashCode());
    }

    @Test
    void merchantsWithDifferentIdsAreNotEqualEvenWithTheSameData() {
        Merchant first = new Merchant("Loja A", CPF, NOW);
        Merchant second = new Merchant("Loja A", CPF, NOW);

        assertThat(first).isNotEqualTo(second);
    }
}
