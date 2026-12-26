package ma.emsi.fraudexa.analyse;

import ma.emsi.fraudexa.modele.ModeleClient;
import ma.emsi.fraudexa.modele.Prediction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class AnalyseCompleteApiTest {
    // Les règles seules donnent 60 à ce message.
    private static final String SOIXANTE = "3afak khless lghrama dyalk lyoum f had lien : http://amende-maroc.example";
    private static final String SIGNAL_MODELE = "Formulation proche d'arnaques fictives apprises par le modèle.";

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private ModeleClient modele;
    private final JsonMapper json = JsonMapper.builder().build();

    private ResultActions analyser(String message) throws Exception {
        return mvc.perform(post("/api/analyses").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new DemandeAnalyse(message)))).andExpect(status().isOk());
    }

    @ParameterizedTest
    @CsvSource({"60, 0.9, 75, ELEVE", "60, 0.6, 60, ELEVE", "60, 0.1, 35, SUSPECT", "60, 0, 30, SUSPECT",
            "0, 1, 50, SUSPECT", "0, 0.6, 30, SUSPECT", "0, 0.55, 28, FAIBLE", "0, 0, 0, FAIBLE"})
    void leScoreEstLaMoyenneDesReglesEtDuModele(int regles, double probabilite, int score, String niveau)
            throws Exception {
        when(modele.predire(anyString())).thenReturn(Optional.of(new Prediction(probabilite, "test-1")));
        analyser(regles == 60 ? SOIXANTE : "Bonjour")
                .andExpect(jsonPath("$.score").value(score))
                .andExpect(jsonPath("$.niveau").value(niveau))
                .andExpect(jsonPath("$.mode").value("COMPLET"))
                .andExpect(jsonPath("$.versionModele").value("test-1"))
                .andExpect(jsonPath("$.signaux", probabilite >= 0.5 ? hasItem(SIGNAL_MODELE) : not(hasItem(SIGNAL_MODELE))));
    }

    @Test
    void uneAnalyseCompleteEstRelueAvecSaVersion() throws Exception {
        when(modele.predire(anyString())).thenReturn(Optional.of(new Prediction(0.9, "test-1")));
        String reponse = analyser(SOIXANTE).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        mvc.perform(get("/api/analyses/{id}", json.readTree(reponse).get("id").asString()))
                .andExpect(jsonPath("$.mode").value("COMPLET"))
                .andExpect(jsonPath("$.versionModele").value("test-1"))
                .andExpect(jsonPath("$.signaux.length()").value(4));
    }

    @Test
    void sansModeleLAnalyseSeReplieSurLesRegles() throws Exception {
        when(modele.predire(anyString())).thenReturn(Optional.empty());
        analyser(SOIXANTE).andExpect(jsonPath("$.score").value(60))
                .andExpect(jsonPath("$.mode").value("DEGRADE"))
                .andExpect(jsonPath("$.versionModele").value(nullValue()))
                .andExpect(jsonPath("$.signaux.length()").value(3));
    }
}
