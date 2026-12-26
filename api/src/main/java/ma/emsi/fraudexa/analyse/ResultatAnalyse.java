package ma.emsi.fraudexa.analyse;

import java.util.List;
import java.util.UUID;

public record ResultatAnalyse(UUID id, int score, Niveau niveau, List<String> signaux,
                              String conseil, String mode, String versionModele) {
    public ResultatAnalyse {
        signaux = List.copyOf(signaux);
    }
}
