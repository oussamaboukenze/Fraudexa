package ma.emsi.fraudexa.analyse;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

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

    @GetMapping("/{id}")
    public DetailAnalyse consulter(@PathVariable UUID id) {
        return service.consulter(id);
    }

    // PUT : une analyse a un seul avis, que l'on peut changer.
    @PutMapping("/{id}/avis")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void donnerAvis(@PathVariable UUID id, @Valid @RequestBody DemandeAvis demande) {
        service.donnerAvis(id, demande.correct());
    }
}
