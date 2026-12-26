package ma.emsi.fraudexa.statistiques;

import ma.emsi.fraudexa.analyse.AnalyseRepository;
import ma.emsi.fraudexa.analyse.Niveau;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StatistiquesController {
    private final AnalyseRepository analyses;

    public StatistiquesController(AnalyseRepository analyses) {
        this.analyses = analyses;
    }

    @GetMapping("/api/statistiques")
    public Statistiques calculer() {
        long faibles = analyses.countByNiveau(Niveau.FAIBLE);
        long suspects = analyses.countByNiveau(Niveau.SUSPECT);
        long eleves = analyses.countByNiveau(Niveau.ELEVE);
        // Le total est la somme des niveaux : les chiffres affichés restent cohérents entre eux.
        return new Statistiques(faibles + suspects + eleves, faibles, suspects, eleves,
                analyses.countByAvisCorrect(true), analyses.countByAvisCorrect(false));
    }
}
