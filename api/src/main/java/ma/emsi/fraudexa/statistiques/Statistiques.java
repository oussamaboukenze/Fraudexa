package ma.emsi.fraudexa.statistiques;

/** Totaux uniquement : aucune analyse individuelle n'est exposée. */
public record Statistiques(long total, long faibles, long suspects, long eleves,
                           long avisCorrects, long avisIncorrects) {
}
