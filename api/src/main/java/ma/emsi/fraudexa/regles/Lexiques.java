package ma.emsi.fraudexa.regles;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;

@Component
public class Lexiques {
    private final Map<String, List<Pattern>> expressions = new HashMap<>();

    public Lexiques() throws IOException {
        for (String langue : List.of("fr", "ar", "darija")) {
            var ressource = new ClassPathResource("regles/" + langue + ".properties");
            try (var lecteur = new InputStreamReader(ressource.getInputStream(), StandardCharsets.UTF_8)) {
                var proprietes = new Properties();
                proprietes.load(lecteur);
                for (String cle : proprietes.stringPropertyNames()) {
                    var motifs = expressions.computeIfAbsent(cle, ignore -> new ArrayList<>());
                    for (String mot : proprietes.getProperty(cle).split("\\|")) {
                        String normalise = Normalisation.normaliser(mot);
                        if (!normalise.isEmpty()) {
                            motifs.add(Pattern.compile("(?<![\\p{L}\\p{N}])"
                                    + Pattern.quote(normalise) + "(?![\\p{L}\\p{N}])"));
                        }
                    }
                }
            }
        }
    }

    public boolean contient(String categorie, String texte) {
        return expressions.getOrDefault(categorie, List.of()).stream()
                .anyMatch(motif -> motif.matcher(texte).find());
    }
}
