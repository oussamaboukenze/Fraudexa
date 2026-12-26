package ma.emsi.fraudexa.modele;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

/** Interroge le service Python. Toute panne donne un résultat vide : l'analyse continue avec les règles. */
@Component
public class ModeleClient {
    private static final Logger JOURNAL = LoggerFactory.getLogger(ModeleClient.class);

    private final boolean active;
    private final RestClient http;
    private final AtomicBoolean disponible = new AtomicBoolean(true);

    public ModeleClient(@Value("${fraudexa.modele.url}") String url,
                        @Value("${fraudexa.modele.delai-ms}") long delaiMs) {
        active = !url.isBlank();
        var delai = Duration.ofMillis(delaiMs);
        // HTTP/1.1 : le serveur Python ne gère pas la négociation HTTP/2 tentée par défaut par Java.
        // Les redirections ne sont pas suivies : le message ne part que vers l'adresse configurée.
        var fabrique = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(delai).build());
        fabrique.setReadTimeout(delai);
        http = RestClient.builder().baseUrl(url).requestFactory(fabrique).build();
    }

    public Optional<Prediction> predire(String message) {
        if (!active) {
            return Optional.empty();
        }
        try {
            var prediction = http.post().uri("/predictions").contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("message", message)).retrieve().body(Prediction.class);
            if (prediction == null || !prediction.valide()) {
                signalerPanne("réponse invalide");
                return Optional.empty();
            }
            if (disponible.compareAndSet(false, true)) {
                JOURNAL.info("Modèle de nouveau disponible.");
            }
            return Optional.of(prediction);
        } catch (RuntimeException exception) {
            // Le type seulement : le texte de l'exception pourrait contenir des données échangées.
            signalerPanne(exception.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private void signalerPanne(String cause) {
        // Une seule ligne par panne, pas une par analyse.
        if (disponible.compareAndSet(true, false)) {
            JOURNAL.warn("Modèle indisponible, analyses avec les règles seules : {}", cause);
        }
    }
}
