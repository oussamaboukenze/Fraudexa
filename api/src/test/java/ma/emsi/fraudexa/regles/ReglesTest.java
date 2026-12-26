package ma.emsi.fraudexa.regles;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class ReglesTest {
    private static final Lexiques LEXIQUES;
    private static final Map<String, Regle> REGLES;

    static {
        try {
            LEXIQUES = new Lexiques();
            REGLES = Map.of("lien", new RegleLien(), "lienSuspect", new RegleLienSuspect(),
                    "secret", new RegleDemandeSecret(LEXIQUES), "paiement", new ReglePaiement(LEXIQUES),
                    "urgence", new RegleUrgence(LEXIQUES), "menace", new RegleMenace(LEXIQUES),
                    "gain", new RegleGain(LEXIQUES));
        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    static Stream<Arguments> casMultilingues() {
        return Stream.of(
                Arguments.of("lien", "fr", "Consultez https://suivi.example/colis", 20),
                Arguments.of("lien", "ar", "الرابط https://suivi.example/colis", 20),
                Arguments.of("lien", "darija-latin", "Chouf had lien https://suivi.example/colis", 20),
                Arguments.of("lien", "darija-arabe", "شوف هاد الرابط https://suivi.example/colis", 20),
                Arguments.of("lienSuspect", "fr", "Consultez https://bit.ly/fictif", 25),
                Arguments.of("lienSuspect", "ar", "تابع https://paypal-securite.example", 25),
                Arguments.of("lienSuspect", "darija-latin", "Chouf https://attijariwafa-verification.example", 25),
                Arguments.of("lienSuspect", "darija-arabe", "شوف https://tinyurl.com/fictif", 25),
                Arguments.of("secret", "fr", "Envoyez votre code pour vérification", 40),
                Arguments.of("secret", "ar", "أَرْسِلْ كَلِمَةَ الْمُرُورِ", 40),
                Arguments.of("secret", "darija-latin", "3afak sift lia lcode", 40),
                Arguments.of("secret", "darija-arabe", "عافاك صيفط ليا نمرة الكارطة", 40),
                Arguments.of("paiement", "fr", "Réglez les frais de livraison", 25),
                Arguments.of("paiement", "ar", "ادفع الرسوم", 25),
                Arguments.of("paiement", "darija-latin", "3afak khless lghrama dyalk", 25),
                Arguments.of("paiement", "darija-arabe", "عافاك خلّص الفاتورة", 25),
                Arguments.of("urgence", "fr", "Répondez IMMÉDIATEMENT", 15),
                Arguments.of("urgence", "ar", "عَاجِلٌ", 15),
                Arguments.of("urgence", "darija-latin", "Dirha daba", 15),
                Arguments.of("urgence", "darija-arabe", "جاوب دابا", 15),
                Arguments.of("menace", "fr", "Votre compte sera bloqué", 15),
                Arguments.of("menace", "ar", "سيتم حظر حسابك", 15),
                Arguments.of("menace", "darija-latin", "Compte dyalk ghadi itbloka", 15),
                Arguments.of("menace", "darija-arabe", "غادي نتابعوك", 15),
                Arguments.of("gain", "fr", "Un revenu garanti sans travailler", 25),
                Arguments.of("gain", "ar", "لقد ربحت جائزة", 25),
                Arguments.of("gain", "darija-latin", "Rbe7ti cadeau", 25),
                Arguments.of("gain", "darija-arabe", "فلوس بلا خدمة", 25),
                Arguments.of("lien", "fr", "Consultez HTTPS://SUIVI.EXAMPLE/colis", 20),
                Arguments.of("lienSuspect", "fr", "Consultez WWW.BIT.LY/fictif", 25)
        );
    }

    @ParameterizedTest(name = "{0} — {1}")
    @MethodSource("casMultilingues")
    void chaqueRegleDetecteLesLangues(String regle, String langue, String message, int poids) {
        var signal = REGLES.get(regle).evaluer(Normalisation.normaliser(message));
        assertThat(signal).isPresent();
        assertThat(signal.orElseThrow().poids()).isEqualTo(poids);
        assertThat(signal.orElseThrow().raison()).isNotBlank().doesNotContain(message);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Votre code est 123456, ne le partagez pas",
            "Votre code bancaire est 123456. Ne communiquez votre code à personne.",
            "N'envoyez votre mot de passe à personne.",
            "رمز الدخول الخاص بك هو 123456، لا تشاركه مع أي شخص",
            "لا ترسل الرمز لأي شخص",
            "Lcode dyalk howa 123456, ma t3tich lcode l chi wa7ed",
            "الكود ديالك هو 123456، ما تعطيش الكود لشي واحد",
            "Voici le numéro de votre carte de fidélité.",
            "Votre colis fictif arrive demain entre 10 h et 12 h.",
            "Rappel : votre facture fictive est disponible dans votre espace client."
    })
    void unCodeLivreOuUnePrecautionNeDemandePasDeSecret(String message) {
        assertThat(REGLES.get("secret").evaluer(Normalisation.normaliser(message))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Envoyez votre numéro de carte", "Donnez votre mot de passe",
            "أرسل رقم البطاقة", "sift lia mot de passe",
            "Ne partagez jamais vos codes. Envoyez votre code pour vérification."})
    void detecteAussiCartesMotsDePasseEtDemandeApresUnePrecaution(String message) {
        assertThat(REGLES.get("secret").evaluer(Normalisation.normaliser(message))).isPresent();
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://paypal.com", "https://aide.paypal.com/aide",
            "https://laposte.fr", "https://attijariwafabank.com", "https://suivi.example",
            "https://suivi.example/paypal", "https://bit.ly.example",
            "https://notpaypal.example", "https://myameli.example"})
    void neConfondPasDomaineCheminEtSousDomaine(String message) {
        assertThat(REGLES.get("lienSuspect").evaluer(message)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"HTTPS://SUIVI.EXAMPLE/colis", "Consultez WWW.EXAMPLE.ORG/page"})
    void lesLiensSontReconnusSansTenirCompteDeLaCasse(String message) {
        assertThat(REGLES.get("lien").evaluer(message)).isPresent();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Consultez WWW.BIT.LY/Fictif", "Bit.LY/fictif",
            "Regardez ICI : HTTP://PayPal-Securite.Example"})
    void lesLiensSuspectsSontReconnusSansTenirCompteDeLaCasse(String message) {
        assertThat(REGLES.get("lienSuspect").evaluer(message)).isPresent();
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://paypal.com.evil.example", "https://paypa1.example",
            "https://pay-pal.example", "https://paypal.com@evil-paypal.example",
            "bit.ly/fictif", "www.ameli-remboursement.example"})
    void detecteQuelquesImitationsEtLiensSansProtocole(String message) {
        assertThat(REGLES.get("lienSuspect").evaluer(message)).isPresent();
    }

    @Test
    void motsEntiersEtCheminsDeLiensNeDeclenchentPasLesAutresRegles() {
        assertThat(REGLES.get("urgence").evaluer("Le mot database ne contient pas daba isolé."))
                .isPresent();
        assertThat(REGLES.get("urgence").evaluer("Une database et un urgentiste."))
                .isEmpty();
        for (String regle : new String[]{"secret", "paiement", "urgence", "menace", "gain"}) {
            assertThat(REGLES.get(regle).evaluer("https://exemple.example/payez/urgent/rbe7ti"))
                    .isEmpty();
        }
    }

    @Test
    void uneRegleNeCompteQuUneFoisEtNeSeDeclenchePasSurUnTexteNeutre() {
        assertThat(REGLES.get("paiement").evaluer("payez payez payez").orElseThrow().poids()).isEqualTo(25);
        REGLES.values().forEach(regle -> assertThat(regle.evaluer("bonjour, rendez-vous demain à midi")).isEmpty());
    }

    @Test
    void uneAdresseEmailSeuleNestPasUnLien() {
        assertThat(REGLES.get("lien").evaluer("Contact : personne@sous-domaine.exemple.test")).isEmpty();
        assertThat(REGLES.get("lien").evaluer("Contact : personne@exemple.test")).isEmpty();
    }
}
