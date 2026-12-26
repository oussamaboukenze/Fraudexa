package ma.emsi.fraudexa.analyse;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Résultat enregistré. Le message analysé n'y figure jamais. */
@Entity
@Table(name = "analyses")
public class Analyse {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    private Instant dateCreation;
    private int score;
    @Enumerated(EnumType.STRING)
    private Niveau niveau;
    @ElementCollection
    @CollectionTable(name = "signaux", joinColumns = @JoinColumn(name = "analyse_id"))
    @OrderColumn(name = "ordre")
    @Column(name = "raison")
    private List<String> signaux = new ArrayList<>();
    private String mode;
    private String versionModele;
    /** Incrémenté à chaque modification pour détecter deux avis simultanés. */
    @Version
    private long version;
    /** Vide tant que l'utilisateur n'a pas répondu à « Résultat correct ? ». */
    private Boolean avisCorrect;

    protected Analyse() {
        // Requis par JPA.
    }

    public Analyse(int score, List<String> signaux, String mode, String versionModele) {
        this.dateCreation = Instant.now();
        this.score = score;
        this.niveau = Niveau.depuisScore(score);
        this.signaux.addAll(signaux);
        this.mode = mode;
        this.versionModele = versionModele;
    }

    public void donnerAvis(boolean correct) {
        this.avisCorrect = correct;
    }

    public ResultatAnalyse versResultat() {
        return new ResultatAnalyse(id, score, niveau, signaux, niveau.conseil(), mode, versionModele);
    }

    public DetailAnalyse versDetail() {
        return new DetailAnalyse(id, score, niveau, List.copyOf(signaux), niveau.conseil(), mode, versionModele,
                dateCreation, avisCorrect);
    }
}
