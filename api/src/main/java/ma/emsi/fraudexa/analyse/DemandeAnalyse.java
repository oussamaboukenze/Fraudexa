package ma.emsi.fraudexa.analyse;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DemandeAnalyse(
        @NotNull
        @Size(min = 1, max = 1000)
        @Pattern(regexp = "(?s).*[^\\p{Z}\\s\\p{Cf}].*")
        String message) {

    // Même un affichage accidentel du DTO ne doit pas révéler le message.
    @Override
    public String toString() {
        return "DemandeAnalyse[message=masqué]";
    }
}
