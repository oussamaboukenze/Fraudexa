package ma.emsi.fraudexa.analyse;

import ma.emsi.fraudexa.regles.MoteurRegles;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AnalyseService {
    private final MoteurRegles moteur;

    public AnalyseService(MoteurRegles moteur) {
        this.moteur = moteur;
    }

    public ResultatAnalyse analyser(String message) {
        var evaluation = moteur.evaluer(message);
        var niveau = Niveau.depuisScore(evaluation.score());
        return new ResultatAnalyse(UUID.randomUUID(), evaluation.score(), niveau,
                evaluation.signaux(), niveau.conseil(), "DEGRADE", null);
    }
}
