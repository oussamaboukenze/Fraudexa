package ma.emsi.fraudexa.securite;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Limitation de débit : deux analyses et un avis par minute et par adresse IP. */
@SpringBootTest(properties = {
        "fraudexa.limites.analyses-par-minute=2",
        "fraudexa.limites.avis-par-minute=1"
})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class ProtectionsRequetesTest {
    private static final String CORPS = "{\"message\":\"Bonjour\"}";

    @Autowired
    private MockMvc mvc;

    private final JsonMapper json = JsonMapper.builder().build();

    private long total() throws Exception {
        String reponse = mvc.perform(get("/api/statistiques")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return json.readTree(reponse).get("total").asLong();
    }

    @Test
    void limiteLesAnalysesEtLesAvisParAdresseSansRecopierLeMessage() throws Exception {
        String premiere = mvc.perform(post("/api/analyses").contentType(MediaType.APPLICATION_JSON).content(CORPS))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String id = json.readTree(premiere).get("id").asString();
        mvc.perform(post("/api/analyses").contentType(MediaType.APPLICATION_JSON).content(CORPS))
                .andExpect(status().isOk());

        long totalAvant = total();
        String canari = "LIMITE_CANARI_8d3f";
        mvc.perform(post("/api/analyses").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"" + canari + "\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string("Retry-After", "60"))
                .andExpect(jsonPath("$.title").value("Trop de requêtes"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(content().string(not(containsString(canari))));
        assertThat(total()).isEqualTo(totalAvant);

        mvc.perform(put("/api/analyses/{id}/avis", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correct\":true}"))
                .andExpect(status().isNoContent());
        mvc.perform(put("/api/analyses/{id}/avis", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correct\":false}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"))
                .andExpect(jsonPath("$.title").value("Trop de requêtes"));
    }
}
