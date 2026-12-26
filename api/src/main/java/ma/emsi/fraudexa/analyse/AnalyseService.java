package ma.emsi.fraudexa.analyse;

import ma.emsi.fraudexa.regles.MoteurRegles;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class AnalyseService {
    private final MoteurRegles moteur;
    private final AnalyseRepository analyses;

    public AnalyseService(MoteurRegles moteur, AnalyseRepository analyses) {
        this.moteur = moteur;
        this.analyses = analyses;
    }

    @Transactional
    public ResultatAnalyse analyser(String message) {
        // Le message s'arrête ici : seule son évaluation est transmise à la base.
        var evaluation = moteur.evaluer(message);
        var analyse = new Analyse(evaluation.score(), evaluation.signaux(), "DEGRADE", null);
        return analyses.save(analyse).versResultat();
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
