package hai704i.hotel.api.securite;

import hai704i.hotel.domaine.InfoHotel;
import hai704i.hotel.service.Fautes.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;

/**
 * UN SEUL endroit traduit les fautes en réponses HTTP, toutes au format RFC 9457
 * ({@code application/problem+json} : type, title, status, detail, instance).
 *
 * <p>Étendre {@link ResponseEntityExceptionHandler} fait passer par le même format les erreurs
 * levées par le noyau de Spring MVC : 405 (avec l'en-tête {@code Allow}, rempli par Spring à
 * partir des méthodes réellement mappées sur l'URI), 406, 415, 400 (corps illisible), 404 (URI inconnue).
 * Avec {@code spring.mvc.problemdetails.enabled=true}, l'API ne répond donc dans AUCUN autre format d'erreur.
 */
@RestControllerAdvice
public class GestionErreurs extends ResponseEntityExceptionHandler {

    private static final Logger JOURNAL = LoggerFactory.getLogger(GestionErreurs.class);
    private static final String BASE = "https://hai704i.umontpellier.fr/probleme/";

    private final InfoHotel hotel;

    GestionErreurs(InfoHotel hotel) {
        this.hotel = hotel;
    }

    private static ProblemDetail probleme(HttpStatus statut, String type, String titre, String detail) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(statut, detail);
        p.setType(URI.create(BASE + type));
        p.setTitle(titre);
        return p;
    }

    // ---- 400 : la requête elle-même est mal formée ---------------------------------------

    @ExceptionHandler(RequeteInvalide.class)
    ProblemDetail requeteInvalide(RequeteInvalide e) {
        return probleme(HttpStatus.BAD_REQUEST, "requete-invalide", "Requête invalide", e.getMessage());
    }

    // ---- 401 / 403 : identité --------------------------------------------------------------

    /** 401 = " authentifiez-vous " : le protocole EXIGE l'en-tête WWW-Authenticate. */
    @ExceptionHandler(NonAuthentifie.class)
    ResponseEntity<ProblemDetail> nonAuthentifie(NonAuthentifie e) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"hotel-" + hotel.code() + "\", charset=\"UTF-8\"")
                .body(probleme(HttpStatus.UNAUTHORIZED, "non-authentifie", "Authentification requise",
                        e.getMessage()));
    }

    /** 403 : l'agence est connue, mais la ressource n'est pas la sienne. */
    @ExceptionHandler(AccesInterdit.class)
    ProblemDetail accesInterdit(AccesInterdit e) {
        return probleme(HttpStatus.FORBIDDEN, "acces-interdit", "Accès interdit", e.getMessage());
    }

    // ---- 404 ----------------------------------------------------------------------------------

    @ExceptionHandler(OffreIntrouvable.class)
    ProblemDetail offreIntrouvable(OffreIntrouvable e) {
        return probleme(HttpStatus.NOT_FOUND, "offre-inconnue", "Offre inconnue", e.getMessage());
    }

    @ExceptionHandler(ReservationIntrouvable.class)
    ProblemDetail reservationIntrouvable(ReservationIntrouvable e) {
        return probleme(HttpStatus.NOT_FOUND, "reservation-inconnue", "Réservation inconnue", e.getMessage());
    }

    // ---- 409 : la demande est valide, mais l'état courant s'y oppose -----------------------------

    @ExceptionHandler(OffreIndisponible.class)
    ProblemDetail offreIndisponible(OffreIndisponible e) {
        return probleme(HttpStatus.CONFLICT, "offre-indisponible", "Offre indisponible", e.getMessage());
    }

    @ExceptionHandler(ReservationDejaAnnulee.class)
    ProblemDetail dejaAnnulee(ReservationDejaAnnulee e) {
        return probleme(HttpStatus.CONFLICT, "reservation-annulee", "Réservation déjà annulée", e.getMessage());
    }

    // ---- 412 / 428 : requêtes conditionnelles ----------------------------------------------------

    @ExceptionHandler(PreconditionEchouee.class)
    ProblemDetail preconditionEchouee(PreconditionEchouee e) {
        return probleme(HttpStatus.PRECONDITION_FAILED, "precondition-echouee",
                "Précondition non satisfaite", e.getMessage());
    }

    @ExceptionHandler(PreconditionRequise.class)
    ProblemDetail preconditionRequise(PreconditionRequise e) {
        return probleme(HttpStatus.PRECONDITION_REQUIRED, "precondition-requise",
                "Précondition requise", e.getMessage());
    }

    // ---- 422 : corps lisible, contenu inacceptable ----------------------------------------------------

    @ExceptionHandler(OffreReferenceeInconnue.class)
    ProblemDetail offreReferencee(OffreReferenceeInconnue e) {
        return probleme(HttpStatus.UNPROCESSABLE_ENTITY, "offre-referencee-inconnue",
                "Demande inacceptable", e.getMessage());
    }

    @ExceptionHandler(CapaciteDepassee.class)
    ProblemDetail capacite(CapaciteDepassee e) {
        return probleme(HttpStatus.UNPROCESSABLE_ENTITY, "capacite-depassee", "Demande inacceptable", e.getMessage());
    }

    @ExceptionHandler(CleIdempotenceReutilisee.class)
    ProblemDetail cleReutilisee(CleIdempotenceReutilisee e) {
        return probleme(HttpStatus.UNPROCESSABLE_ENTITY, "cle-idempotence-reutilisee",
                "Clé d'idempotence réutilisée", e.getMessage());
    }

    /**
     Échec de validation : 422, car la syntaxe JSON est correcte et c'est le CONTENU qui est
     inacceptable. Un corps illisible (JSON cassé) mérite 400 : Spring le rend déjà
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e, HttpHeaders entetes, HttpStatusCode statut, WebRequest requete) {

        String detail = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + " : " + f.getDefaultMessage())
                .sorted()
                .reduce((a, b) -> a + " ; " + b)
                .orElse("demande invalide");
        // handleExceptionInternal renseigne aussi « instance » (l'URI de la requête) dans le problème.
        return handleExceptionInternal(e,
                probleme(HttpStatus.UNPROCESSABLE_ENTITY, "demande-invalide", "Demande invalide", detail),
                entetes, HttpStatus.UNPROCESSABLE_ENTITY, requete);
    }

    // ---- 500 : filet de sécurité ----------------------------------------------------------------------

    /** Une faute imprévue ne doit jamais sortir en trace brute : on journalise, on rend un problème générique. */
    @ExceptionHandler(Exception.class)
    ProblemDetail imprevu(Exception e) {
        JOURNAL.error("erreur imprévue", e);
        return probleme(HttpStatus.INTERNAL_SERVER_ERROR, "erreur-interne", "Erreur interne",
                "une erreur imprévue s'est produite ; elle a été journalisée");
    }
}
