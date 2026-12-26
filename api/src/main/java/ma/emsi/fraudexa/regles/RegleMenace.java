package ma.emsi.fraudexa.regles;

import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class RegleMenace implements Regle {
    private final Lexiques lexiques;

    public RegleMenace(Lexiques lexiques) {
        this.lexiques = lexiques;
    }

    @Override
    public Optional<Signal> evaluer(String message) {
        return lexiques.contient("menace", Liens.sansLiens(message))
                ? Optional.of(new Signal(15, "Menace de blocage, d'amende ou de poursuites.")) : Optional.empty();
    }
}
