package ma.emsi.fraudexa.regles;

import java.util.Optional;

public interface Regle {
    Optional<Signal> evaluer(String messageNormalise);
}
