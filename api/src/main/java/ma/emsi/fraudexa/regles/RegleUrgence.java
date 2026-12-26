package ma.emsi.fraudexa.regles;

import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class RegleUrgence implements Regle {
    private final Lexiques lexiques;

    public RegleUrgence(Lexiques lexiques) {
        this.lexiques = lexiques;
    }

    @Override
    public Optional<Signal> evaluer(String message) {
        return lexiques.contient("urgence", Liens.sansLiens(message))
                ? Optional.of(new Signal(15, "Incitation à agir dans l'urgence.")) : Optional.empty();
    }
}
