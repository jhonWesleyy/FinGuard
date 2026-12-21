package com.finguard.payments;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/**
 * Sobe a aplicação inteira numa porta aleatória, com PostgreSQL real, e chama os endpoints
 * por HTTP, como o healthcheck do docker-compose fará.
 * O HttpClient do JDK não depende de nenhuma API de teste do Spring.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
class HealthCheckIT {

    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    // Prova que a aplicação sobe com o banco e que a readiness (que inclui o banco) responde UP.
    // É esta URL que o docker-compose consulta.
    @Test
    void readinessIsUpWhenDatabaseIsAvailable() throws Exception {
        HttpResponse<String> response = get("/actuator/health/readiness");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"status\":\"UP\"");
    }

    // Prova que as probes estão habilitadas fora do Kubernetes; sem probes.enabled, daria 404.
    @Test
    void livenessIsUp() throws Exception {
        HttpResponse<String> response = get("/actuator/health/liveness");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"status\":\"UP\"");
    }

    // Prova que só o health está exposto: o /env mostraria variáveis de ambiente e configuração.
    @Test
    void envEndpointIsNotExposed() throws Exception {
        assertThat(get("/actuator/env").statusCode()).isEqualTo(404);
    }

    // Prova o show-details: never: a resposta não revela os componentes (ex.: "db") para quem chama.
    @Test
    void healthDoesNotExposeDetails() throws Exception {
        assertThat(get("/actuator/health").body()).doesNotContain("components");
    }

    private HttpResponse<String> get(String path) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build();
        return HTTP.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
