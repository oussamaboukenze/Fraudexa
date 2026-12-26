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
        if (raccourcisseurs.stream().anyMatch(connu -> appartient(domaine, connu))) {
            return true;
        }
        for (String marque : marques.stringPropertyNames()) {
            // Quelques substitutions courantes, sans calcul de similarité complexe.
            String simplifie = domaine.replace('0', 'o').replace('1', 'l').replace('3', 'e');
            boolean officiel = Arrays.stream(marques.getProperty(marque).split("\\|"))
                    .anyMatch(connu -> appartient(domaine, connu));
            if (simplifie.replace("-", "").contains(marque) && !officiel) {
                return true;
            }
        }
        return false;
    }

    private boolean appartient(String domaine, String connu) {
        return domaine.equals(connu) || domaine.endsWith("." + connu);
    }
}
