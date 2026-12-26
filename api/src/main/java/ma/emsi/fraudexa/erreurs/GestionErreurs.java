package ma.emsi.fraudexa.erreurs;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GestionErreurs extends ResponseEntityExceptionHandler {
    @Override
    protected ResponseEntity<Object> createResponseEntity(Object body, HttpHeaders headers,
                                                          HttpStatusCode status, WebRequest request) {
        // Ignorer les détails techniques : ils peuvent contenir la valeur refusée.
        return new ResponseEntity<>(probleme(status.value()), headers, status);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> erreurInattendue(Exception exception) {
        // Ne pas journaliser l'exception : certaines exceptions contiennent le corps JSON.
        return ResponseEntity.internalServerError().body(probleme(500));
    }

    private ProblemDetail probleme(int statut) {
        String titre = switch (statut) {
            case 400 -> "Requête invalide";
            case 404 -> "Ressource introuvable";
            case 405 -> "Méthode non autorisée";
            case 406 -> "Format de réponse non accepté";
            case 415 -> "Format de requête non accepté";
            default -> "Erreur du service";
        };
        String detail = switch (statut) {
            case 400 -> "Envoyez un objet JSON avec un message texte non vide de 1 à 1000 caractères.";
            case 404 -> "La ressource demandée n'existe pas.";
            case 405 -> "Cette méthode HTTP n'est pas autorisée pour cette ressource.";
            case 406 -> "Demandez une réponse au format JSON.";
            case 415 -> "Utilisez le type de contenu application/json.";
            default -> "Une erreur interne est survenue. Réessayez plus tard.";
        };
        var probleme = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(statut), detail);
        probleme.setTitle(titre);
        return probleme;
    }
}
