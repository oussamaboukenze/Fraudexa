package ma.emsi.fraudexa.erreurs;

import jakarta.persistence.OptimisticLockException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.UUID;

@RestControllerAdvice
public class GestionErreurs extends ResponseEntityExceptionHandler {
    private static final Logger JOURNAL = LoggerFactory.getLogger(GestionErreurs.class);

    @Override
    protected ResponseEntity<Object> createResponseEntity(Object body, HttpHeaders headers,
                                                          HttpStatusCode status, WebRequest request) {
        // Ignorer les détails techniques : ils peuvent contenir la valeur refusée.
        var probleme = probleme(status.value());
        if (status.value() == 400 && estRouteAvis(request)) {
            probleme.setDetail("Envoyez un objet JSON avec un champ correct valant true ou false.");
        }
        return new ResponseEntity<>(probleme, headers, status);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException exception, HttpHeaders headers,
                                                        HttpStatusCode status, WebRequest request) {
        // Un identifiant qui n'est pas un UUID ne désigne aucune analyse ; les autres
        // conversions gardent le statut prévu par Spring (400).
        if (exception instanceof MethodArgumentTypeMismatchException conversion
                && conversion.getRequiredType() == UUID.class) {
            return createResponseEntity(null, headers, HttpStatus.NOT_FOUND, request);
        }
        return createResponseEntity(null, headers, status, request);
    }

    @ExceptionHandler({ObjectOptimisticLockingFailureException.class, OptimisticLockException.class})
    public ResponseEntity<Object> conflitDeModification() {
        // Deux modifications simultanées du même résultat : la seconde est refusée.
        return ResponseEntity.status(HttpStatus.CONFLICT).body(probleme(409));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> erreurInattendue(Exception exception) {
        // Le type suffit au diagnostic ; le texte de l'exception pourrait contenir le corps JSON.
        JOURNAL.error("Erreur inattendue : {}", exception.getClass().getName());
        return ResponseEntity.internalServerError().body(probleme(500));
    }

    private boolean estRouteAvis(WebRequest request) {
        if (request instanceof ServletWebRequest servlet) {
            String uri = servlet.getRequest().getRequestURI();
            String contexte = servlet.getRequest().getContextPath();
            String chemin = contexte == null || contexte.isEmpty() ? uri : uri.substring(contexte.length());
            return chemin.matches("/api/analyses/[^/]+/avis/?");
        }
        return false;
    }

    private ProblemDetail probleme(int statut) {
        String titre = switch (statut) {
            case 400 -> "Requête invalide";
            case 404 -> "Ressource introuvable";
            case 405 -> "Méthode non autorisée";
            case 406 -> "Format de réponse non accepté";
            case 409 -> "Conflit de modification";
            case 415 -> "Format de requête non accepté";
            default -> "Erreur du service";
        };
        String detail = switch (statut) {
            case 400 -> "Envoyez un objet JSON avec un message texte non vide de 1 à 1000 caractères.";
            case 404 -> "La ressource demandée n'existe pas.";
            case 405 -> "Cette méthode HTTP n'est pas autorisée pour cette ressource.";
            case 406 -> "Demandez une réponse au format JSON.";
            case 409 -> "Ce résultat a été modifié simultanément. Rechargez-le puis réessayez.";
            case 415 -> "Utilisez le type de contenu application/json.";
            default -> "Une erreur interne est survenue. Réessayez plus tard.";
        };
        var probleme = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(statut), detail);
        probleme.setTitle(titre);
        return probleme;
    }
}
