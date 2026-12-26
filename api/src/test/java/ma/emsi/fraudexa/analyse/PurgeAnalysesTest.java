package ma.emsi.fraudexa.analyse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class PurgeAnalysesTest {
    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PurgeAnalyses purge;

    private final JsonMapper json = JsonMapper.builder().build();

    private UUID analyser(String message) throws Exception {
        String reponse = mvc.perform(post("/api/analyses").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new DemandeAnalyse(message))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return UUID.fromString(json.readTree(reponse).get("id").asString());
    }

    @Test
    void supprimeSeulementLesAnalysesPlusAnciennesQueLaRetentionEtLeursSignaux() throws Exception {
        UUID ancienne = analyser("Envoyez votre code, payez immédiatement et cliquez sur https://bit.ly/x");
        UUID recente = analyser("Bonjour");
        jdbc.update("update analyses set date_creation = ? where id = ?",
                OffsetDateTime.now(ZoneOffset.UTC).minusDays(31), ancienne);

        int supprimees = purge.purger();

        assertThat(supprimees).isGreaterThanOrEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from analyses where id = ?", Integer.class, ancienne)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from signaux where analyse_id = ?", Integer.class, ancienne)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from analyses where id = ?", Integer.class, recente)).isEqualTo(1);
    }

    @Test
    void uneRetentionNulleDesactiveLaPurge() {
        AnalyseRepository depot = mock(AnalyseRepository.class);
        assertThat(new PurgeAnalyses(depot, 0).purger()).isZero();
        assertThat(new PurgeAnalyses(depot, -5).purger()).isZero();
        verifyNoInteractions(depot);
    }
}
