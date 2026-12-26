package ma.emsi.fraudexa.analyse;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AnalyseRepository extends JpaRepository<Analyse, UUID> {
    long countByNiveau(Niveau niveau);

    long countByAvisCorrect(boolean correct);
}
