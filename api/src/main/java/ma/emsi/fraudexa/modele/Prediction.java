package ma.emsi.fraudexa.modele;

/** Réponse du service Python : probabilité d'arnaque entre 0 et 1, et version du modèle. */
public record Prediction(Double probabilite, String version) {
    boolean valide() {
        // La comparaison écarte aussi NaN ; 100 est la taille de la colonne version_modele.
        return probabilite != null && probabilite >= 0 && probabilite <= 1
                && version != null && !version.isBlank() && version.length() <= 100;
    }
}
