package ma.emsi.fraudexa.analyse;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Analyse relue en base : le résultat, sa date et l'avis éventuel. */
public record DetailAnalyse(UUID id, int score, Niveau niveau, List<String> signaux, String conseil,
                            String mode, String versionModele, Instant dateCreation, Boolean avisCorrect) {
}
