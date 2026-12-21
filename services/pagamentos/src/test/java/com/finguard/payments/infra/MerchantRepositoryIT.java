package com.finguard.payments.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finguard.payments.TestcontainersConfig;
import com.finguard.payments.domain.Merchant;
import com.finguard.payments.domain.MerchantRepository;
import jakarta.persistence.EntityManagerFactory;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import javax.sql.DataSource;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Testes de persistência do lojista contra PostgreSQL real, com o esquema criado pelo Flyway.
 *
 * <p>Decisões de montagem, que valem como molde para os outros repositórios:
 * <ul>
 *   <li>{@code @DataJpaTest} sobe só JPA, Flyway e repositórios: mais rápido que a aplicação inteira.</li>
 *   <li>{@code replace = NONE}: sem isso, o Spring tentaria trocar o banco por um em memória.</li>
 *   <li>{@code NOT_SUPPORTED}: o {@code @DataJpaTest} abriria uma transação por teste e faria
 *       rollback no fim. Aí o INSERT só aconteceria no flush (ou nunca), e os erros de constraint
 *       não apareceriam onde os testes esperam. Cada passo roda na própria transação, com commit
 *       de verdade, via {@link TransactionTemplate}, como acontece em produção.</li>
 *   <li>Como há commit, a tabela é limpa depois de cada teste.</li>
 * </ul>
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import(TestcontainersConfig.class)
class MerchantRepositoryIT {

    private static final Instant NOW = Instant.parse("2026-12-21T14:30:00.123456Z");
    private static final String CPF = "12345678909";
    private static final String NUMERIC_CNPJ = "11222333000181";
    private static final String ALPHANUMERIC_CNPJ = "12ABC34501DE35";

    // A porta do domínio, e não SpringDataMerchantRepository: o teste prova que o Spring Data
    // implementa a interface que o código de negócio vai usar.
    @Autowired
    private MerchantRepository repository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private DataSource dataSource;

    private TransactionTemplate tx;
    private JdbcTemplate jdbc;
    private Statistics statistics;

    @BeforeEach
    void setUp() {
        tx = new TransactionTemplate(transactionManager);
        jdbc = new JdbcTemplate(dataSource);
        statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM merchant");
    }

    // (a) O QUE PROVA: salvar um lojista novo executa exatamente um comando SQL, o INSERT, sem
    // SELECT antes.
    // POR QUÊ: o id é gerado no construtor, então nunca é nulo. Sem @Version, o isNew() do
    // Spring Data olharia o id, concluiria "não é novo" e chamaria merge(), que faz um SELECT
    // pelo id antes de gravar. Com @Version nulo, isNew() dá true e o save chama persist().
    // COMO: as estatísticas do Hibernate contam os comandos. O clear() fica imediatamente antes
    // do save, para que nada de antes (inclusive o setUp) entre na conta. O INSERT acontece no
    // commit, que ainda está dentro do TransactionTemplate.
    @Test
    void savingANewMerchantRunsASingleInsertWithoutPriorSelect() {
        Merchant merchant = new Merchant("Loja Exemplo", CPF, NOW);

        tx.executeWithoutResult(status -> {
            statistics.clear();
            repository.save(merchant);
        });

        assertThat(statistics.getPrepareStatementCount())
                .as("comandos SQL executados (só o INSERT)")
                .isEqualTo(1);
        assertThat(statistics.getEntityInsertCount()).as("INSERTs").isEqualTo(1);
        assertThat(statistics.getEntityLoadCount()).as("entidades carregadas por SELECT").isZero();
        // O Hibernate preenche a versão inicial no INSERT; ela é a base do lock otimista.
        assertThat(jdbc.queryForObject("SELECT version FROM merchant WHERE id = ?", Long.class, merchant.getId()))
                .isZero();
    }

    // (b) O QUE PROVA: salvar um lojista com um id que já existe falha, e o registro original
    // continua intacto.
    // POR QUÊ: com merge(), o segundo save faria um UPDATE e sobrescreveria o outro lojista em
    // silêncio. Com persist(), o INSERT viola a chave primária, o Spring traduz o erro para
    // DataIntegrityViolationException e nada é alterado.
    // COMO: o id é copiado por reflexão, simulando um bug que monte um objeto com id
    // existente. O segundo save roda em outra transação, com contexto de persistência vazio,
    // então quem detecta a colisão é o banco, não o cache do Hibernate.
    @Test
    void savingAMerchantWithAnExistingIdFailsInsteadOfOverwriting() {
        Merchant original = new Merchant("Loja Original", CPF, NOW);
        tx.executeWithoutResult(status -> repository.save(original));

        Merchant impostor = new Merchant("Loja Impostora", NUMERIC_CNPJ, NOW);
        ReflectionTestUtils.setField(impostor, "id", original.getId());

        assertThatThrownBy(() -> tx.executeWithoutResult(status -> repository.save(impostor)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(e -> assertThat(rootCauseMessage(e)).contains("merchant_pk"));

        Merchant stored = repository.findById(original.getId()).orElseThrow();
        assertThat(stored.getName()).isEqualTo("Loja Original");
        assertThat(stored.getDocument()).isEqualTo(CPF);
    }

    // (c) O QUE PROVA: os três formatos de documento e o createdAt voltam do banco iguais ao
    // que foi gravado, e o objeto lido é igual (equals) ao original.
    // POR QUÊ: garante que o mapeamento JPA bate com a V1 (tipos, tamanhos, fuso UTC,
    // precisão de microssegundos) e que equals pelo id funciona entre instâncias diferentes.
    // COMO: a leitura roda fora da transação do save, então vem do banco, não do cache.
    @ParameterizedTest
    @ValueSource(strings = {CPF, NUMERIC_CNPJ, ALPHANUMERIC_CNPJ})
    void storesAndReadsBackEveryDocumentFormat(String document) {
        Merchant original = new Merchant("Loja Exemplo", document, NOW);
        tx.executeWithoutResult(status -> repository.save(original));

        Merchant found = repository.findById(original.getId()).orElseThrow();

        assertThat(found).isNotSameAs(original).isEqualTo(original);
        assertThat(found.getName()).isEqualTo("Loja Exemplo");
        assertThat(found.getDocument()).isEqualTo(document);
        assertThat(found.getCreatedAt()).isEqualTo(NOW);
    }

    // (d) O QUE PROVA: o hashCode não muda com o persist, e um HashSet montado antes do save
    // continua encontrando o lojista (inclusive a instância lida do banco).
    // POR QUÊ: se o id viesse do banco, o hash mudaria no persist e o objeto "sumiria" de
    // HashSet/HashMap. É um bug clássico de entidades JPA.
    @Test
    void hashCodeIsStableAcrossPersist() {
        Merchant merchant = new Merchant("Loja Exemplo", CPF, NOW);
        int hashBeforeSave = merchant.hashCode();
        Set<Merchant> set = new HashSet<>(Set.of(merchant));

        tx.executeWithoutResult(status -> repository.save(merchant));
        Merchant found = repository.findById(merchant.getId()).orElseThrow();

        assertThat(merchant.hashCode()).isEqualTo(hashBeforeSave);
        assertThat(set).contains(merchant).contains(found);
    }

    // (e) O QUE PROVA: dois lojistas com o mesmo documento violam merchant_document_uk, e a
    // mensagem do erro não contém o documento.
    // POR QUÊ: o UNIQUE no banco é a única garantia contra cadastro duplicado sob concorrência
    // (duas requisições ao mesmo tempo passariam por qualquer checagem feita antes do INSERT).
    // A mensagem sem o documento prova o logServerErrorDetail=false do application.yml (LGPD).
    @Test
    void duplicateDocumentViolatesUniqueConstraintWithoutLeakingIt() {
        tx.executeWithoutResult(status -> repository.save(new Merchant("Loja A", CPF, NOW)));

        assertThatThrownBy(() -> tx.executeWithoutResult(status -> repository.save(new Merchant("Loja B", CPF, NOW))))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(e -> assertThat(rootCauseMessage(e))
                        .contains("merchant_document_uk")
                        .doesNotContain(CPF));
    }

    // (f) O QUE PROVA: o CHECK do banco recusa documentos inválidos mesmo quando o domínio é
    // contornado.
    // POR QUÊ: defesa em profundidade. Um script, uma migração futura ou um bug podem gravar
    // sem passar pelo construtor do Merchant.
    // COMO: INSERT direto por JDBC, sem JPA nem domínio. Minúsculas também são recusadas: o
    // banco exige o documento já normalizado.
    @ParameterizedTest
    @ValueSource(strings = {"1234567890123", "12abc34501de35", "12ABC34501DE3X", "123.456.789-09"})
    void databaseCheckRejectsInvalidDocumentsInsertedBypassingTheDomain(String invalidDocument) {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO merchant (id, version, name, document, created_at) VALUES (?, 0, ?, ?, ?)",
                UUID.randomUUID(), "Loja Exemplo", invalidDocument, Timestamp.from(NOW)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(e -> assertThat(rootCauseMessage(e)).contains("merchant_document_ck"));
    }

    private static String rootCauseMessage(Throwable e) {
        return NestedExceptionUtils.getMostSpecificCause(e).getMessage();
    }
}
