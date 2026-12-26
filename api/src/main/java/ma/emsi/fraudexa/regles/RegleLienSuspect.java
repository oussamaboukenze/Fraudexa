package ma.emsi.fraudexa.regles;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

@Component
public class RegleLienSuspect implements Regle {
    private final List<String> raccourcisseurs;
    private final Properties marques = new Properties();

    public RegleLienSuspect() throws IOException {
        try (var lecteur = new InputStreamReader(new ClassPathResource("regles/domaines.properties")
                .getInputStream(), StandardCharsets.UTF_8)) {
            marques.load(lecteur);
        }
        raccourcisseurs = Arrays.asList(marques.getProperty("raccourcisseurs").split("\\|"));
        marques.remove("raccourcisseurs");
    }

    @Override
    public Optional<Signal> evaluer(String message) {
        boolean suspect = Liens.extraire(message).stream().map(Liens::domaine).anyMatch(this::suspect);
        return suspect ? Optional.of(new Signal(25, "Lien raccourci ou domaine imitant une marque connue."))
                : Optional.empty();
    }

    private boolean suspect(String domaine) {
        if (domaine.isEmpty()) {
            return false;
        }
        if (raccourcisseurs.stream().anyMatch(connu -> appartient(domaine, connu))) {
            return true;
        }
        // Quelques substitutions courantes, sans calcul de similarité complexe.
        String simplifie = domaine.replace('0', 'o').replace('1', 'l').replace('3', 'e');
        for (String marque : marques.stringPropertyNames()) {
            boolean officiel = Arrays.stream(marques.getProperty(marque).split("\\|"))
                    .anyMatch(connu -> appartient(domaine, connu) || appartient(simplifie, connu));
            if (!officiel && imiteMarque(simplifie, marque)) {
                return true;
            }
        }
        return false;
    }

    // La marque doit être une étiquette entière du domaine, ou un mot séparé par un tiret :
    // « paypal-secure.example » et « pay-pal.example » sont suspects, « notpaypal.example » non.
    private boolean imiteMarque(String domaineSimplifie, String marque) {
        List<String> etiquettesSansTirets = Arrays.asList(domaineSimplifie.replace("-", "").split("\\."));
        List<String> mots = Arrays.asList(domaineSimplifie.split("[.-]"));
        return etiquettesSansTirets.contains(marque) || mots.contains(marque);
    }

    private boolean appartient(String domaine, String connu) {
        return domaine.equals(connu) || domaine.endsWith("." + connu);
    }
}
