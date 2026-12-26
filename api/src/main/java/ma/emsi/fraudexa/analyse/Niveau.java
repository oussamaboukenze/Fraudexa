package ma.emsi.fraudexa.analyse;

public enum Niveau {
    FAIBLE, SUSPECT, ELEVE;

    public static Niveau depuisScore(int score) {
        if (score < 0 || score > 100) {
            throw new IllegalArgumentException("Le score doit être compris entre 0 et 100.");
        }
        if (score < 30) {
            return FAIBLE;
        }
        return score < 60 ? SUSPECT : ELEVE;
    }

    public String conseil() {
        return switch (this) {
            case FAIBLE -> "Peu de signaux repérés. Vérifiez néanmoins l'expéditeur par un canal officiel.";
            case SUSPECT -> "Ce message est suspect. Vérifiez la demande auprès de l'organisme par un canal officiel.";
            case ELEVE -> "Risque élevé : ne répondez pas, ne payez pas et ne cliquez pas sur les liens. Contactez l'organisme par un canal officiel.";
        } + " Ne communiquez jamais un code ou un mot de passe.";
    }
}
