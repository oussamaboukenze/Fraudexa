package ma.emsi.fraudexa.erreurs;

import jakarta.persistence.OptimisticLockException;
import ma.emsi.fraudexa.analyse.AnalyseRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ExtendWith(OutputCaptureExtension.class)
class ErreurInterneTest {
    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private AnalyseRepository analyses;

    @Test
    void unePanneDeLaBaseEstJournaliseeParSonTypeSeulement(CapturedOutput sortie) throws Exception {
        String canari = "CONFIDENTIEL_PANNE_93b2";
        when(analyses.save(any())).thenThrow(new IllegalStateException(canari));
        var reponse = mvc.perform(post("/api/analyses").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Bonjour\"}"))
                .andExpect(status().isInternalServerError()).andReturn().getResponse();
        assertThat(reponse.getContentAsString(StandardCharsets.UTF_8)).doesNotContain(canari);
        assertThat(sortie.getAll()).contains("java.lang.IllegalStateException").doesNotContain(canari);
    }

    @Test
    void unConflitDeModificationRenvoie409SansFuite() throws Exception {
        when(analyses.save(any())).thenThrow(new OptimisticLockException("détail interne"));
        mvc.perform(post("/api/analyses").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Bonjour\"}"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Conflit de modification"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value(
                        "Ce résultat a été modifié simultanément. Rechargez-le puis réessayez."));
    }
}
