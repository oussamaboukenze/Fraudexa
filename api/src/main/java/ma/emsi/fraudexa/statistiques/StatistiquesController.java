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
        return analyses.statistiques(Niveau.FAIBLE, Niveau.SUSPECT, Niveau.ELEVE);
    }
}
