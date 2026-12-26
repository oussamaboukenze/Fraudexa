package ma.emsi.fraudexa.regles;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class Liens {
    // Analyse syntaxique uniquement : aucun client HTTP, aucune résolution DNS.
    // Insensible à la casse : HTTP:// ou Bit.LY ne doivent pas contourner les règles.
    // Un nom de domaine a au plus 127 parties : sans cette limite, un texte très long viderait la pile.
    private static final Pattern LIEN = Pattern.compile(
            "(?<![\\p{L}\\p{N}@._-])(?:https?://[^\\s<>\"']+|www\\.[^\\s<>\"']+"
                    + "|(?:[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\\.){1,126}[a-z]{2,63}"
                    + "(?:[/:?#][^\\s<>\"']*)?)(?![\\p{L}\\p{N}])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final String PONCTUATION_FINALE = ".,;!?،؛؟)]}";

    private Liens() {
    }

    public static List<String> extraire(String texte) {
        return LIEN.matcher(texte).results().map(resultat -> sansPonctuationFinale(resultat.group())).toList();
    }

    private static String sansPonctuationFinale(String lien) {
        int fin = lien.length();
        while (fin > 0 && PONCTUATION_FINALE.indexOf(lien.charAt(fin - 1)) >= 0) {
            fin--;
        }
        return lien.substring(0, fin);
    }

    public static String sansLiens(String texte) {
        return LIEN.matcher(texte).replaceAll(" ");
    }

    public static String domaine(String lien) {
        try {
            var uri = URI.create(lien.contains("://") ? lien : "https://" + lien);
            return uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException exception) {
            return "";
        }
    }
}
