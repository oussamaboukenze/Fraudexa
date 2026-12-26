package ma.emsi.fraudexa.regles;

import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class RegleGain implements Regle {
    private final Lexiques lexiques;

    public RegleGain(Lexiques lexiques) {
        this.lexiques = lexiques;
    }

    @Override
    public Optional<Signal> evaluer(String message) {
        return lexiques.contient("gain", Liens.sansLiens(message))
                ? Optional.of(new Signal(25, "Promesse de gain, d'argent facile ou d'emploi irréaliste.")) : Optional.empty();
    }
}
