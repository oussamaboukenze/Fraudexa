package ma.emsi.fraudexa.regles;

import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class RegleLien implements Regle {
    @Override
    public Optional<Signal> evaluer(String message) {
        return Liens.extraire(message).isEmpty() ? Optional.empty()
                : Optional.of(new Signal(20, "Présence d'un lien."));
    }
}
