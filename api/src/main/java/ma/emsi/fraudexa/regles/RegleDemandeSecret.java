package ma.emsi.fraudexa.regles;

import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class RegleDemandeSecret implements Regle {
    private final Lexiques lexiques;

    public RegleDemandeSecret(Lexiques lexiques) {
        this.lexiques = lexiques;
    }

    @Override
    public Optional<Signal> evaluer(String message) {
        // Une précaution reconnue inhibe la règle dans la même proposition seulement.
        String texte = Liens.sansLiens(message);
        for (String proposition : texte.split("[.!?;،؛؟\\n]+")) {
            if (lexiques.contient("demande-secret", proposition)
                    && !lexiques.contient("negation-secret", proposition)) {
                return Optional.of(new Signal(40, "Demande de transmission d'un code, mot de passe ou numéro de carte."));
            }
        }
        return Optional.empty();
    }
}
