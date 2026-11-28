package hai704i.agence.api.securite;

import java.net.URI;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import hai704i.agence.api.vue.Vues.IncidentVue;
import hai704i.agence.service.FautesAgence.AmontIndisponible;
import hai704i.agence.service.FautesAgence.OffreInconnue;
import hai704i.agence.service.FautesAgence.RefusMetier;
import hai704i.agence.service.FautesAgence.RequeteInvalide;
import hai704i.agence.service.FautesAgence.ReservationInconnue;

/**
  QUI est en faute ?

   le comparateur   400, 404, 422 + les refus métier de l'hôtel relayés (409, 412, 422, 428)
   l'amont          502 Bad Gateway : un hôtel (ou tous) a répondu de travers ou pas du tout
                    504 Gateway Timeout : tout l'amont a été trop lent
   l'agence         500 : défaut imprévu, journalisé, jamais de trace brute dans la réponse

   Un 500 ici voudrait dire "l'agence est cassée " : elle ne le dit jamais quand le défaut est chez l'hôtel
 */
@RestControllerAdvice
public class GestionErreurs extends ResponseEntityExceptionHandler {

    private static final Logger JOURNAL = LoggerFactory.getLogger(GestionErreurs.class);
    private static final String BASE = "https://hai704i.umontpellier.fr/probleme/";

    private static ProblemDetail probleme(HttpStatusCode statut, String type, String titre, String detail) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(statut, detail);
        p.setType(URI.create(BASE + type));
        p.setTitle(titre);
        return p;
    }

    @ExceptionHandler(RequeteInvalide.class)
    ProblemDetail requeteInvalide(RequeteInvalide e) {
        return probleme(HttpStatus.BAD_REQUEST, "requete-invalide", "Requête invalide", e.getMessage());
    }

    @ExceptionHandler(OffreInconnue.class)
    ProblemDetail offreInconnue(OffreInconnue e) {
        return probleme(HttpStatus.NOT_FOUND, "offre-inconnue", "Offre inconnue", e.getMessage());
    }

    @ExceptionHandler(ReservationInconnue.class)
    ProblemDetail reservationInconnue(ReservationInconnue e) {
        return probleme(HttpStatus.NOT_FOUND, "reservation-inconnue", "Réservation inconnue", e.getMessage());
    }

    /** La décision vient de l'hôtel ; l'agence la relaie avec le même statut et dit de quel hôtel elle vient */
    @ExceptionHandler(RefusMetier.class)
    ProblemDetail refusMetier(RefusMetier e) {
        ProblemDetail p = probleme(HttpStatus.valueOf(e.statut()), "refus-hotel", "Refus de l'hôtel", e.getMessage());
        p.setProperty("hotel", e.hotel());
        return p;
    }

    /** Le problème est en amont : 504 si tout le monde a été trop lent, 502 sinon ; les incidents sont nommés */
    @ExceptionHandler(AmontIndisponible.class)
    ProblemDetail amont(AmontIndisponible e) {
        HttpStatus statut = e.delaiDepasse() ? HttpStatus.GATEWAY_TIMEOUT : HttpStatus.BAD_GATEWAY;
        ProblemDetail p = probleme(statut, "amont-indisponible", "Hôtel(s) indisponible(s)", e.getMessage());
        List<IncidentVue> incidents = e.incidents().stream().map(IncidentVue::depuis).toList();
        p.setProperty("incidents", incidents);
        return p;
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e, HttpHeaders entetes, HttpStatusCode statut, WebRequest requete) {

        String detail = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + " : " + f.getDefaultMessage())
                .sorted()
                .reduce((a, b) -> a + " ; " + b)
                .orElse("demande invalide");
        return handleExceptionInternal(e,
                probleme(HttpStatus.UNPROCESSABLE_ENTITY, "demande-invalide", "Demande invalide", detail),
                entetes, HttpStatus.UNPROCESSABLE_ENTITY, requete);
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail imprevu(Exception e) {
        JOURNAL.error("erreur imprévue", e);
        return probleme(HttpStatus.INTERNAL_SERVER_ERROR, "erreur-interne", "Erreur interne",
                "une erreur imprévue s'est produite ; elle a été journalisée");
    }
}
