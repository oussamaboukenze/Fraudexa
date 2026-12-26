package ma.emsi.fraudexa.analyse;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analyses")
public class AnalyseController {
    private final AnalyseService service;

    public AnalyseController(AnalyseService service) {
        this.service = service;
    }

    @PostMapping
    public ResultatAnalyse analyser(@Valid @RequestBody DemandeAnalyse demande) {
        return service.analyser(demande.message());
    }
}
