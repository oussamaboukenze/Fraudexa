package ma.emsi.fraudexa.analyse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Supprime les résultats trop anciens : seuls score, niveau, raisons et avis existent en base. */
@Service
public class PurgeAnalyses {
    private final AnalyseRepository analyses;
    private final long retentionJours;

    public PurgeAnalyses(AnalyseRepository analyses,
                         @Value("${fraudexa.retention-jours:30}") long retentionJours) {
        this.analyses = analyses;
        this.retentionJours = retentionJours;
    }

    @Scheduled(cron = "${fraudexa.purge-cron:0 0 3 * * *}")
    @Transactional
    public int purger() {
        if (retentionJours <= 0) {
            return 0; // Rétention désactivée.
        }
        Instant limite = Instant.now().minus(Duration.ofDays(retentionJours));
        List<Analyse> anciennes = analyses.findByDateCreationBefore(limite);
        // deleteAll supprime aussi les signaux associés (collection d'éléments).
        analyses.deleteAll(anciennes);
        return anciennes.size();
    }
}
