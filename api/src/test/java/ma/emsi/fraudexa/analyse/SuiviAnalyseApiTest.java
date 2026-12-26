package ma.emsi.fraudexa.analyse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Consultation, avis et statistiques. Les totaux sont comparés avant/après : rien n'est effacé. */
@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class SuiviAnalyseApiTest {
    private static final String ELEVE = "3afak khless lghrama dyalk lyoum f had lien : http://amende-maroc.example";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;

    private final JsonMapper json = JsonMapper.builder().build();

    private JsonNode lire(ResultActions reponse) throws Exception {
        return json.readTree(reponse.andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    private JsonNode analyser(String message) throws Exception {
        return lire(mvc.perform(post("/api/analyses").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new DemandeAnalyse(message)))));
    }

    private ResultActions donnerAvis(Object id, String corps) throws Exception {
        return mvc.perform(put("/api/analyses/{id}/avis", id).contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    private JsonNode statistiques() throws Exception {
        return lire(mvc.perform(get("/api/statistiques")));
    }

    @Test
    void uneAnalyseEstConsultableAvecSesRaisonsDansLOrdre() throws Exception {
        var resultat = analyser(ELEVE);
        var detail = lire(mvc.perform(get("/api/analyses/{id}", resultat.get("id").asString())));
        for (String champ : new String[]{"id", "score", "niveau", "signaux", "conseil", "mode", "versionModele"}) {
            assertThat(detail.get(champ)).as(champ).isEqualTo(resultat.get(champ));
        }
        assertThat(detail.get("signaux").size()).isEqualTo(3);
        assertThat(detail.get("avisCorrect").isNull()).isTrue();
        assertThat(Instant.parse(detail.get("dateCreation").asString()))
                .isCloseTo(Instant.now(), within(1, java.time.temporal.ChronoUnit.MINUTES));
    }

    @Test
    void unAvisEstEnregistrePuisModifiableSansEtreCompteDeuxFois() throws Exception {
        var avant = statistiques();
        String id = analyser("Bonjour").get("id").asString();
        donnerAvis(id, "{\"correct\":true}").andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(get("/api/analyses/{id}", id)).andExpect(jsonPath("$.avisCorrect").value(true));
        donnerAvis(id, "{\"correct\":false}").andExpect(status().isNoContent());
        mvc.perform(get("/api/analyses/{id}", id)).andExpect(jsonPath("$.avisCorrect").value(false));
        var apres = statistiques();
        assertThat(apres.get("avisCorrects").asLong()).isEqualTo(avant.get("avisCorrects").asLong());
        assertThat(apres.get("avisIncorrects").asLong()).isEqualTo(avant.get("avisIncorrects").asLong() + 1);
    }

    @Test
    void lesStatistiquesComptentChaqueNiveau() throws Exception {
        var avant = statistiques();
        analyser("Bonjour");
        analyser("أرسل الرمز الآن لتأكيد حسابك");
        analyser(ELEVE);
        analyser(ELEVE);
        var apres = statistiques();
        assertThat(apres.size()).isEqualTo(6);
        assertThat(apres.get("total").asLong() - avant.get("total").asLong()).isEqualTo(4);
        assertThat(apres.get("faibles").asLong() - avant.get("faibles").asLong()).isEqualTo(1);
        assertThat(apres.get("suspects").asLong() - avant.get("suspects").asLong()).isEqualTo(1);
        assertThat(apres.get("eleves").asLong() - avant.get("eleves").asLong()).isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"00000000-0000-4000-8000-000000000000", "pas-un-uuid"})
    void unIdentifiantInconnuDonne404(String id) throws Exception {
        mvc.perform(get("/api/analyses/{id}", id)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Ressource introuvable"));
        donnerAvis(id, "{\"correct\":true}").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "", "null", "{\"correct\":null}", "{\"correct\":\"true\"}", "{\"correct\":1}",
            "{\"correct\":true,\"commentaire\":\"texte\"}"})
    void unAvisInvalideEstRefuseEtNonEnregistre(String corps) throws Exception {
        String id = analyser("Bonjour").get("id").asString();
        donnerAvis(id, corps).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail")
                .value("Envoyez un objet JSON avec un champ correct valant true ou false."));
        mvc.perform(get("/api/analyses/{id}", id)).andExpect(jsonPath("$.avisCorrect").value(nullValue()));
    }

    @Test
    void leMessageNEstJamaisEcritEnBase() throws Exception {
        String canari = "CONFIDENTIEL_BASE_41d7";
        String id = analyser(canari + " envoyez votre code http://" + canari + ".example").get("id").asString();
        var analyse = jdbc.queryForMap("select * from analyses where id = ?", UUID.fromString(id));
        var signaux = jdbc.queryForList("select * from signaux where analyse_id = ?", UUID.fromString(id));
        assertThat(analyse).hasSize(8);
        assertThat(signaux).hasSize(2);
        assertThat((analyse.toString() + signaux).toLowerCase()).doesNotContain(canari.toLowerCase());
    }
}
