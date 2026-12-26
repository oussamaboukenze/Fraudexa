package ma.emsi.fraudexa.regles;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class NormalisationTest {
    @ParameterizedTest
    @CsvSource({
            "'  RÉGLEZ   IMMÉDIATEMENT  ', 'reglez immediatement'",
            "'أَرْسِلْ الرَّمْزَ', 'ارسل الرمز'",
            "'عَــاجِلٌ', 'عاجل'",
            "'3AFAK KHLESS DABA', '3afak khless daba'",
            "'AUJOURD’HUI', 'aujourd''hui'",
            "'envoyez  votre\tcode', 'envoyez votre code'",
            "'ur\u200bgent', 'urgent'"
    })
    void normaliseAccentsArabeEspacesEtCasse(String entree, String attendu) {
        assertThat(Normalisation.normaliser(entree)).isEqualTo(attendu);
    }
}
