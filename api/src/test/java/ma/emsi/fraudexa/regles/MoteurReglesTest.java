package ma.emsi.fraudexa.regles;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class MoteurReglesTest {
    private MoteurRegles moteur;

    @BeforeEach
    void preparer() throws IOException {
        var lexiques = new Lexiques();
        moteur = new MoteurRegles(new RegleLien(), new RegleLienSuspect(), new RegleDemandeSecret(lexiques),
                new ReglePaiement(lexiques), new RegleUrgence(lexiques), new RegleMenace(lexiques),
                new RegleGain(lexiques));
    }

    @Test
    void exempleObligatoireDonneExactementSoixanteEtTroisRaisons() {
        var resultat = moteur.evaluer("3afak khless lghrama dyalk lyoum f had lien : http://amende-maroc.example");
        assertThat(resultat.score()).isEqualTo(60);
        assertThat(resultat.signaux()).containsExactly("Présence d'un lien.", "Demande de paiement.",
                "Incitation à agir dans l'urgence.");
    }

    @Test
    void plafonneLaSommeA100() {
        var resultat = moteur.evaluer("Envoyez votre code. Payez immédiatement. Votre compte sera bloqué. "
                + "Vous avez gagné : https://bit.ly/fictif");
        assertThat(resultat.score()).isEqualTo(100);
        assertThat(resultat.signaux()).hasSize(7);
    }

    @Test
    void messageNeutreEtCodeLivreRestentAZero() {
        assertThat(moteur.evaluer("Bonjour, à demain !").score()).isZero();
        assertThat(moteur.evaluer("Votre code est 123456, ne le partagez pas").score()).isZero();
    }
}
