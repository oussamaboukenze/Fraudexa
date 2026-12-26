package ma.emsi.fraudexa.regles;

import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class ReglePaiement implements Regle {
    private final Lexiques lexiques;

    public ReglePaiement(Lexiques lexiques) {
        this.lexiques = lexiques;
    }

    @Override
    public Optional<Signal> evaluer(String message) {
        return lexiques.contient("paiement", Liens.sansLiens(message))
                ? Optional.of(new Signal(25, "Demande de paiement.")) : Optional.empty();
    }
}
