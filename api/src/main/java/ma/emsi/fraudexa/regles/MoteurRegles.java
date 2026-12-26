package ma.emsi.fraudexa.regles;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class MoteurRegles {
    private final List<Regle> regles;

    public MoteurRegles(RegleLien lien, RegleLienSuspect lienSuspect, RegleDemandeSecret secret,
                        ReglePaiement paiement, RegleUrgence urgence, RegleMenace menace, RegleGain gain) {
        // Ordre stable des raisons, identique à celui du cahier des charges.
        regles = List.of(lien, lienSuspect, secret, paiement, urgence, menace, gain);
    }

    public Evaluation evaluer(String message) {
        String normalise = Normalisation.normaliser(message);
        var signaux = regles.stream().map(regle -> regle.evaluer(normalise))
                .flatMap(Optional::stream).toList();
        int score = Math.min(100, signaux.stream().mapToInt(Signal::poids).sum());
        return new Evaluation(score, signaux.stream().map(Signal::raison).toList());
    }

    public record Evaluation(int score, List<String> signaux) {
    }
}
