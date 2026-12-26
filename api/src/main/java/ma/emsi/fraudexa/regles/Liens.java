package ma.emsi.fraudexa.regles;

import java.net.URI;
import java.util.List;
import java.util.regex.Pattern;

public final class Liens {
    // Analyse syntaxique uniquement : aucun client HTTP, aucune résolution DNS.
    private static final Pattern LIEN = Pattern.compile(
            "(?<![\\p{L}\\p{N}@._-])(?:https?://[^\\s<>\"']+|www\\.[^\\s<>\"']+"
                    + "|(?:[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\\.)+[a-z]{2,63}"
                    + "(?:[/:?#][^\\s<>\"']*)?)(?![\\p{L}\\p{N}])");

    private Liens() {
    }

    public static List<String> extraire(String texte) {
        return LIEN.matcher(texte).results().map(resultat -> resultat.group()
                .replaceAll("[.,;!?،؛)\\]}]+$", "")).toList();
    }

    public static String sansLiens(String texte) {
        return LIEN.matcher(texte).replaceAll(" ");
    }

    public static String domaine(String lien) {
        try {
            var uri = URI.create(lien.contains("://") ? lien : "https://" + lien);
            return uri.getHost() == null ? "" : uri.getHost();
        } catch (IllegalArgumentException exception) {
            return "";
        }
    }
}
