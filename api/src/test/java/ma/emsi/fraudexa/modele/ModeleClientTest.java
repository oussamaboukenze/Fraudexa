package ma.emsi.fraudexa.modele;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeout;

/** Le faux service local reproduit les réponses et les pannes possibles du service Python. */
@ExtendWith(OutputCaptureExtension.class)
class ModeleClientTest {
    private static final String CANARI = "CONFIDENTIEL_MODELE_5e21";
    private static final String REPONSE_VALIDE = "{\"probabilite\":0.87,\"version\":\"test-1\"}";

    private HttpServer serveur;
    private volatile int statut = 200;
    private volatile String reponse = REPONSE_VALIDE;
    private volatile long attenteMs;
    private volatile String corpsRecu;
    private final AtomicInteger appels = new AtomicInteger();

    @BeforeEach
    void demarrer() throws IOException {
        serveur = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        serveur.createContext("/", echange -> {
            appels.incrementAndGet();
            corpsRecu = echange.getRequestMethod() + " " + echange.getRequestURI() + " "
                    + new String(echange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            try {
                Thread.sleep(attenteMs);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
            byte[] octets = reponse.getBytes(StandardCharsets.UTF_8);
            echange.getResponseHeaders().add("Content-Type", "application/json");
            if (statut == 302) {
                echange.getResponseHeaders().add("Location", "/ailleurs");
            }
            echange.sendResponseHeaders(statut, octets.length);
            echange.getResponseBody().write(octets);
            echange.close();
        });
        serveur.start();
    }

    @AfterEach
    void arreter() {
        serveur.stop(0);
    }

    private ModeleClient client() {
        return new ModeleClient("http://127.0.0.1:" + serveur.getAddress().getPort(), 1000);
    }

    @Test
    void transmetLeMessageEtLitLaPrediction() {
        assertThat(client().predire("3afak أرسل « é »")).contains(new Prediction(0.87, "test-1"));
        assertThat(corpsRecu).isEqualTo("POST /predictions {\"message\":\"3afak أرسل « é »\"}");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "500|{\"detail\":\"erreur\"}", "400|{}", "302|{}", "200|{", "200|null", "200|{}", "200|[]",
            "200|{\"probabilite\":1.2,\"version\":\"v\"}", "200|{\"probabilite\":-0.1,\"version\":\"v\"}",
            "200|{\"probabilite\":\"NaN\",\"version\":\"v\"}", "200|{\"probabilite\":0.5}",
            "200|{\"probabilite\":0.5,\"version\":\" \"}", "200|{\"version\":\"v\"}"})
    void uneReponseInutilisableDonneUnResultatVideSansFuite(int statut, String reponse, CapturedOutput sortie) {
        this.statut = statut;
        this.reponse = reponse;
        assertThat(client().predire(CANARI)).isEmpty();
        assertThat(appels).hasValue(1);
        assertThat(sortie.getAll()).contains("Modèle indisponible").doesNotContain(CANARI);
    }

    @Test
    void unServiceTropLentEstAbandonne() {
        attenteMs = 3000;
        var client = client();
        assertTimeout(Duration.ofMillis(2500), () -> assertThat(client.predire("Bonjour")).isEmpty());
    }

    @Test
    void unServiceArretePuisRelanceEstReutiliseEtJournaliseUneFois(CapturedOutput sortie) {
        var client = client();
        statut = 503;
        assertThat(client.predire("Bonjour")).isEmpty();
        assertThat(client.predire("Bonjour")).isEmpty();
        statut = 200;
        assertThat(client.predire("Bonjour")).isPresent();
        assertThat(sortie.getAll()).containsOnlyOnce("Modèle indisponible").containsOnlyOnce("de nouveau disponible");
    }

    @Test
    void unServiceAbsentDonneUnResultatVide() {
        var client = client();
        serveur.stop(0);
        assertThat(client.predire("Bonjour")).isEmpty();
    }

    @Test
    void uneAdresseVideDesactiveLeModeleSansAlerte(CapturedOutput sortie) {
        assertThat(new ModeleClient("", 1000).predire("Bonjour")).isEmpty();
        assertThat(sortie.getAll()).doesNotContain("indisponible");
    }
}
