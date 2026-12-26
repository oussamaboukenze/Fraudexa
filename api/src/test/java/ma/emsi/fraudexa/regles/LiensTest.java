package ma.emsi.fraudexa.regles;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LiensTest {
    @Test
    void retireLaPonctuationFinaleSansToucherAuLien() {
        assertThat(Liens.extraire("Voir https://exemple.test/a?b=1!). Ou www.exemple.test؟ Ou evil.example."))
                .containsExactly("https://exemple.test/a?b=1", "www.exemple.test", "evil.example");
    }

    @Test
    void supporteUnTexteTresLong() {
        assertThat(Liens.extraire("a.".repeat(100_000))).isEmpty();
        assertThat(Liens.extraire("https://exemple.test/" + "!".repeat(100_000))).containsExactly("https://exemple.test/");
    }
}
