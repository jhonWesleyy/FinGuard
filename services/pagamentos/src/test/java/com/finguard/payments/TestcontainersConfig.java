package com.finguard.payments;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * PostgreSQL real para os testes de integração.
 * A imagem é a mesma do docker-compose: testar num banco e rodar em outro esconde diferenças
 * de SQL, de tipos e de constraints.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfig {

    @Bean
    @ServiceConnection // O Spring Boot lê URL, usuário e senha do contêiner; nada fica fixo no teste.
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer("postgres:16");
    }
}
