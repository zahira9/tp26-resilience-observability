package ma.uca.mlia.resilience;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;

/**
 * TP 26 - verifie que :
 *  1. le service repond normalement (mode OK)
 *  2. en panne, le fallback est servi (pas d'erreur 500 pour l'utilisateur)
 *  3. apres assez d'echecs, le circuit s'ouvre
 *  4. l'actuator expose les metriques et le circuit breaker
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ResilienceTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private CircuitBreakerRegistry registry;

    @Autowired
    private ServiceAmont amont;

    private String url(String p) {
        return "http://localhost:" + port + p;
    }

    @BeforeEach
    void reinitialiser() {
        amont.setMode(ServiceAmont.Mode.OK);
        registry.circuitBreaker("amont").reset();
    }

    @Test
    void appelNormal() {
        var r = rest.getForEntity(url("/api/appel"), Map.class);
        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(r.getBody().get("reponse")).isEqualTo("reponse OK");
    }

    @Test
    void panneProduitUneReponseDegradee() {
        amont.setMode(ServiceAmont.Mode.PANNE);
        var r = rest.getForEntity(url("/api/appel"), Map.class);
        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(String.valueOf(r.getBody().get("reponse"))).startsWith("service degrade");
    }

    @Test
    void leCircuitSOuvreApresLesEchecs() {
        amont.setMode(ServiceAmont.Mode.PANNE);
        for (int i = 0; i < 12; i++) {
            rest.getForEntity(url("/api/appel"), Map.class);
        }
        var cb = registry.circuitBreaker("amont");
        assertThat(cb.getState().name()).isIn("OPEN", "HALF_OPEN");
        assertThat(cb.getMetrics().getNumberOfFailedCalls()).isGreaterThan(0);
    }

    @Test
    void actuatorExposeLaSanteEtLesMetriques() {
        var h = rest.getForEntity(url("/actuator/health"), Map.class);
        assertThat(h.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(String.valueOf(h.getBody().get("status"))).isEqualTo("UP");

        var m = rest.getForEntity(url("/actuator/metrics"), Map.class);
        assertThat(m.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(m.getBody().get("names")).isNotNull();

        var cb = rest.getForEntity(url("/actuator/circuitbreakers"), Map.class);
        assertThat(cb.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}