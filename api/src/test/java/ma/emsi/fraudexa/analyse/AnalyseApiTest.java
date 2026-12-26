package ma.emsi.fraudexa.analyse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ExtendWith(OutputCaptureExtension.class)
class AnalyseApiTest {
    @Autowired
    private MockMvc mvc;

    private final JsonMapper json = JsonMapper.builder().build();

    private String corps(String message) {
        return json.writeValueAsString(new DemandeAnalyse(message));
    }

    @Test
    void exempleObligatoireRespecteToutLeContrat() throws Exception {
        var reponse = mvc.perform(post("/api/analyses").contentType(MediaType.APPLICATION_JSON)
                        .content(corps("3afak khless lghrama dyalk lyoum f had lien : http://amende-maroc.example")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(60))
                .andExpect(jsonPath("$.niveau").value("ELEVE"))
                .andExpect(jsonPath("$.mode").value("DEGRADE"))
                .andExpect(jsonPath("$.versionModele").value(nullValue()))
                .andExpect(jsonPath("$.signaux.length()").value(3))
                .andExpect(jsonPath("$.signaux[0]").value("Présence d'un lien."))
                .andExpect(jsonPath("$.signaux[1]").value("Demande de paiement."))
                .andExpect(jsonPath("$.signaux[2]").value("Incitation à agir dans l'urgence."))
                .andExpect(jsonPath("$.conseil").isNotEmpty())
                .andExpect(jsonPath("$.message").doesNotExist())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        var resultat = json.readTree(reponse);
        assertThat(resultat.size()).isEqualTo(7);
        assertThat(UUID.fromString(resultat.get("id").asString())).isNotNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Bonjour", "Bonjour, votre colis fictif arrive demain.",
            "Votre code est 123456, ne le partagez pas", "مرحبا", "Salam a sa7bi"})
    void accepteLesMessagesLegitimes(String message) throws Exception {
        mvc.perform(post("/api/analyses").contentType(MediaType.APPLICATION_JSON).content(corps(message)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(0))
                .andExpect(jsonPath("$.niveau").value("FAIBLE"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "\n\t\r", "\u00a0\u202f", "\u200b\u200f"})
    void refuseLesMessagesVides(String message) throws Exception {
        mvc.perform(post("/api/analyses").contentType(MediaType.APPLICATION_JSON).content(corps(message)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(resultat -> {
                    var probleme = json.readTree(resultat.getResponse().getContentAsString(StandardCharsets.UTF_8));
                    // RFC 9457 §3.1.1 : l'absence de type signifie about:blank.
                    assertThat(probleme.has("type") ? probleme.get("type").asString() : "about:blank")
                            .isEqualTo("about:blank");
                })
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Requête invalide"))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 1000})
    void accepteLesBornesDeLongueur(int taille) throws Exception {
        mvc.perform(post("/api/analyses").contentType(MediaType.APPLICATION_JSON).content(corps("a".repeat(taille))))
                .andExpect(status().isOk());
    }

    @Test
    void refuse1001Caracteres() throws Exception {
        mvc.perform(post("/api/analyses").contentType(MediaType.APPLICATION_JSON).content(corps("a".repeat(1001))))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "null", "[]", "{", "", "{\"message\":42}", "{\"message\":42.5}",
            "{\"message\":true}", "{\"message\":{}}", "{\"message\":[\"bonjour\"]}",
            "{\"message\":\"bonjour\",\"inconnu\":1}"})
    void refuseLesJsonInvalidesSansDetailsTechniques(String corps) throws Exception {
        mvc.perform(post("/api/analyses").contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Requête invalide"))
                .andExpect(jsonPath("$.detail").value(
                        "Envoyez un objet JSON avec un message texte non vide de 1 à 1000 caractères."))
                .andExpect(jsonPath("$.exception").doesNotExist())
                .andExpect(jsonPath("$.errors").doesNotExist());
    }

    @Test
    void aucuneTraceDuTexteDansLesReponsesOuLesJournaux(CapturedOutput sortie) throws Exception {
        String canari = "CONFIDENTIEL_FRAUDEXA_7c9801";
        for (String corps : new String[]{corps(canari), corps(canari.repeat(50)),
                "{\"message\":\"" + canari, "{\"message\":{\"secret\":\"" + canari + "\"}}"}) {
            var resultat = mvc.perform(post("/api/analyses").contentType(MediaType.APPLICATION_JSON).content(corps))
                    .andReturn();
            assertThat(resultat.getResponse().getStatus()).isIn(200, 400);
            assertThat(resultat.getResponse().getContentAsString(StandardCharsets.UTF_8)).doesNotContain(canari);
        }
        assertThat(new DemandeAnalyse(canari).toString()).doesNotContain(canari);
        assertThat(sortie.getAll()).doesNotContain(canari);
    }

    @Test
    void seulHealthEstExposeDansActuator() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
        for (String chemin : new String[]{"/actuator", "/actuator/env", "/actuator/metrics", "/actuator/info"}) {
            mvc.perform(get(chemin)).andExpect(status().isNotFound());
        }
    }

    @Test
    void routeInconnueRetourneUnProblemeFrancais() throws Exception {
        mvc.perform(get("/inconnue"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Ressource introuvable"))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void refuseUnAutreTypeDeContenu() throws Exception {
        mvc.perform(post("/api/analyses").contentType(MediaType.TEXT_PLAIN).content("bonjour"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.title").value("Format de requête non accepté"));
    }

    @Test
    void laRacineSertLaPageDAccueil() throws Exception {
        var reponse = mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("index.html"))
                .andReturn().getResponse();
        assertThat(reponse.getHeader("Content-Security-Policy"))
                .contains("default-src 'self'").contains("script-src 'self'").contains("frame-ancestors 'none'");
        assertThat(reponse.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(reponse.getHeader("X-Frame-Options")).isEqualTo("DENY");
        assertThat(reponse.getHeader("Referrer-Policy")).isEqualTo("no-referrer");
    }

    @Test
    void lesReponsesApiNeSontPasMisEnCache() throws Exception {
        var reponse = mvc.perform(get("/api/statistiques"))
                .andExpect(status().isOk()).andReturn().getResponse();
        assertThat(reponse.getHeader("Cache-Control")).isEqualTo("no-store");
        assertThat(reponse.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
    }

    @Test
    void refuseUnCorpsTropVolumineuxSansLeRecopier() throws Exception {
        String canari = "CORPS_TROP_GRAND_5e1a";
        String corps = "{\"message\":\"" + canari + "a".repeat(17000) + "\"}";
        mvc.perform(post("/api/analyses").contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Requête trop volumineuse"))
                .andExpect(jsonPath("$.status").value(413))
                .andExpect(jsonPath("$.detail").value("Le corps de la requête dépasse la taille maximale autorisée."))
                .andExpect(content().string(not(containsString(canari))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/index.html", "/styles.css", "/app.js", "/favicon.svg"})
    void lesRessourcesWebSontServiesParLaMemeApplication(String chemin) throws Exception {
        var reponse = mvc.perform(get(chemin)).andExpect(status().isOk()).andReturn().getResponse();
        assertThat(reponse.getContentAsByteArray()).isNotEmpty();
        assertThat(reponse.getHeader("Access-Control-Allow-Origin")).isNull();
    }
}
