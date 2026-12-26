package ma.emsi.fraudexa.analyse;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class NiveauTest {
    @ParameterizedTest
    @CsvSource({"0, FAIBLE", "29, FAIBLE", "30, SUSPECT", "59, SUSPECT", "60, ELEVE", "100, ELEVE"})
    void respecteLesBornes(int score, Niveau attendu) {
        assertThat(Niveau.depuisScore(score)).isEqualTo(attendu);
        assertThat(attendu.conseil()).contains("Ne communiquez jamais un code ou un mot de passe.");
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 101})
    void refuseUnScoreHorsBornes(int score) {
        assertThatIllegalArgumentException().isThrownBy(() -> Niveau.depuisScore(score));
    }
}
