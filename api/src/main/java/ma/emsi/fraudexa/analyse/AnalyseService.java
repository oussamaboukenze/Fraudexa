package ma.emsi.fraudexa.analyse;

import ma.emsi.fraudexa.modele.ModeleClient;
import ma.emsi.fraudexa.modele.Prediction;
import ma.emsi.fraudexa.regles.MoteurRegles;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.UUID;

@Service
public class AnalyseService {
    private static final String SIGNAL_MODELE = "Formulation proche d'arnaques fictives apprises par le modèle.";

    private final MoteurRegles moteur;
    private final ModeleClient modele;
    private final AnalyseRepository analyses;

    public AnalyseService(MoteurRegles moteur, ModeleClient modele, AnalyseRepository analyses) {
        this.moteur = moteur;
        this.modele = modele;
        this.analyses = analyses;
    }

    // Pas de transaction ici : une connexion à la base ne doit pas attendre la réponse du modèle.
    public ResultatAnalyse analyser(String message) {
        // Le message s'arrête ici : seule son évaluation est transmise à la base.
        var regles = moteur.evaluer(message);
        var analyse = modele.predire(message)
                .map(prediction -> complete(regles, prediction))
                .orElseGet(() -> new Analyse(regles.score(), regles.signaux(), "DEGRADE", null));
        return analyses.save(analyse).versResultat();
    }

    /** Mode COMPLET : les règles et le modèle comptent chacun pour moitié. */
    private Analyse complete(MoteurRegles.Evaluation regles, Prediction prediction) {
        int score = (int) Math.round((regles.score() + 100 * prediction.probabilite()) / 2);
        var signaux = new ArrayList<>(regles.signaux());
        if (prediction.probabilite() >= 0.5) {
            signaux.add(SIGNAL_MODELE);
        }
        return new Analyse(score, signaux, "COMPLET", prediction.version());
    }

    @Transactional(readOnly = true)
    public DetailAnalyse consulter(UUID id) {
        return trouver(id).versDetail();
    }

    @Transactional
    public void donnerAvis(UUID id, boolean correct) {
        // L'entité est suivie par JPA : la modification est écrite en fin de transaction.
        trouver(id).donnerAvis(correct);
    }

    private Analyse trouver(UUID id) {
        return analyses.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
