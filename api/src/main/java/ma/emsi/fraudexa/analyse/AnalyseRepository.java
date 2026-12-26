package ma.emsi.fraudexa.analyse;

import ma.emsi.fraudexa.statistiques.Statistiques;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AnalyseRepository extends JpaRepository<Analyse, UUID> {
    /** Une seule requête agrégée : les six totaux viennent du même instantané. */
    @Query("""
            select new ma.emsi.fraudexa.statistiques.Statistiques(
                count(a),
                coalesce(sum(case when a.niveau = :faible then 1L else 0L end), 0L),
                coalesce(sum(case when a.niveau = :suspect then 1L else 0L end), 0L),
                coalesce(sum(case when a.niveau = :eleve then 1L else 0L end), 0L),
                coalesce(sum(case when a.avisCorrect = true then 1L else 0L end), 0L),
                coalesce(sum(case when a.avisCorrect = false then 1L else 0L end), 0L))
            from Analyse a
            """)
    Statistiques statistiques(@Param("faible") Niveau faible, @Param("suspect") Niveau suspect,
                              @Param("eleve") Niveau eleve);

    List<Analyse> findByDateCreationBefore(Instant limite);
}
