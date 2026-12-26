package ma.emsi.fraudexa.regles;

import java.text.Normalizer;
import java.util.Locale;

public final class Normalisation {
    private Normalisation() {
    }

    public static String normaliser(String texte) {
        return Normalizer.normalize(texte, Normalizer.Form.NFKD)
                .replaceAll("\\p{M}+", "") // Accents et voyelles/diacritiques arabes.
                .replace("ـ", "") // Tatweel (allongement décoratif arabe).
                .replaceAll("\\p{Cf}", "") // Caractères de formatage invisibles.
                .toLowerCase(Locale.ROOT)
                .replace('’', '\'')
                .replaceAll("[\\s\\p{Z}]+", " ")
                .strip();
    }
}
