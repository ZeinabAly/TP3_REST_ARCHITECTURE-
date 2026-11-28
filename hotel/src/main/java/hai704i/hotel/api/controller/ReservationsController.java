package hai704i.hotel.api.controller;

import hai704i.hotel.api.securite.AuthentificationInterceptor;
import hai704i.hotel.api.vue.ClientVue;
import hai704i.hotel.api.vue.DemandeReservationVue;
import hai704i.hotel.api.vue.ModificationReservationVue;
import hai704i.hotel.api.vue.ReservationVue;
import hai704i.hotel.domaine.Client;
import hai704i.hotel.domaine.Reservation;
import hai704i.hotel.service.ServiceReservations;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

/**
 Les réservations (l'agence est authentifiée par AuthentificationInterceptor
 AVANT que ce contrôleur ne soit appelé : 401 passe avant toute validation).

 POST   /api/v1/reservations        201 + Location + ETag ; rejeu (même clé) : 200
 GET    /api/v1/reservations/{id}   200 + ETag
 PUT    /api/v1/reservations/{id}   200 + nouvel ETag ; If-Match obligatoire (428 / 412)
 DELETE /api/v1/reservations/{id}   204 : annulation LOGIQUE ; déjà annulée : 409

 */
// [Bonus C - OpenAPI] Documentation Swagger des opérations protégées par authentification Basic sur les réservations.
@Tag(name = "Réservations", description = "Gestion des réservations par les agences authentifiées")
@RestController
@RequestMapping("/api/v1/reservations")
public class ReservationsController {

    private final ServiceReservations service;

    ReservationsController(ServiceReservations service) {
        this.service = service;
    }

    private static String base() {
        return ServletUriComponentsBuilder.fromCurrentContextPath().toUriString();
    }

    private static String etag(Reservation r) {
        return "\"" + r.version() + "\"";
    }

    private static Client client(ClientVue v) {
        return new Client(v.nom().trim(), v.courriel().trim());
    }

    // [Bonus C - OpenAPI] @Parameter(hidden = true) masque l'attribut interne injecté par AuthentificationInterceptor.
    @Operation(summary = "Créer une réservation", description = "Crée une réservation pour l'agence authentifiée avec gestion de l'idempotence (Idempotency-Key).")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Réservation créée (en-têtes Location et ETag fournis)"),
            @ApiResponse(responseCode = "200", description = "Rejeu idempotent : réservation déjà existante pour cette clé"),
            @ApiResponse(responseCode = "401", description = "Authentification HTTP Basic manquante ou invalide"),
            @ApiResponse(responseCode = "409", description = "Offre déjà réservée (conflit)"),
            @ApiResponse(responseCode = "422", description = "Données invalides, offre inconnue ou capacité dépassée")
    })
    @PostMapping
    public ResponseEntity<ReservationVue> creer(
            @Parameter(hidden = true) @RequestAttribute(AuthentificationInterceptor.ATTRIBUT_AGENCE) String agence,
            @Valid @RequestBody DemandeReservationVue demande,
            @RequestHeader(name = "Idempotency-Key", required = false) String cle) {

        var creation = service.creer(agence, demande.offreId(), client(demande.client()),
                demande.personnes(), cle);
        Reservation r = creation.reservation();
        ReservationVue vue = ReservationVue.depuis(r, base());
        URI emplacement = URI.create(base() + "/api/v1/reservations/" + r.id());

        if (creation.rejeu()) {
            return ResponseEntity.ok()
                    .location(emplacement)
                    .eTag(etag(r))
                    .header("Idempotent-Replay", "true")
                    .body(vue);
        }
        return ResponseEntity.created(emplacement).eTag(etag(r)).body(vue);
    }

    @Operation(summary = "Consulter une réservation")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Détail de la réservation avec son ETag"),
            @ApiResponse(responseCode = "401", description = "Authentification HTTP Basic requise"),
            @ApiResponse(responseCode = "403", description = "La réservation appartient à une autre agence"),
            @ApiResponse(responseCode = "404", description = "Réservation inconnue")
    })
    @GetMapping("/{id}")
    public ResponseEntity<ReservationVue> une(
            @Parameter(hidden = true) @RequestAttribute(AuthentificationInterceptor.ATTRIBUT_AGENCE) String agence,
            @PathVariable String id) {

        Reservation r = service.lire(agence, id);
        return ResponseEntity.ok().eTag(etag(r)).body(ReservationVue.depuis(r, base()));
    }

    @Operation(summary = "Modifier une réservation", description = "Remplace le client et le nombre de personnes sous condition de version (If-Match obligatoire).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Réservation mise à jour avec nouvel ETag"),
            @ApiResponse(responseCode = "401", description = "Authentification HTTP Basic requise"),
            @ApiResponse(responseCode = "403", description = "La réservation appartient à une autre agence"),
            @ApiResponse(responseCode = "404", description = "Réservation inconnue"),
            @ApiResponse(responseCode = "409", description = "Réservation déjà annulée"),
            @ApiResponse(responseCode = "412", description = "Version périmée (ETag If-Match non concordant)"),
            @ApiResponse(responseCode = "422", description = "Données invalides ou capacité dépassée"),
            @ApiResponse(responseCode = "428", description = "En-tête If-Match manquant")
    })
    @PutMapping("/{id}")
    public ResponseEntity<ReservationVue> remplacer(
            @Parameter(hidden = true) @RequestAttribute(AuthentificationInterceptor.ATTRIBUT_AGENCE) String agence,
            @PathVariable String id,
            @Valid @RequestBody ModificationReservationVue demande,
            @RequestHeader(name = "If-Match", required = false) String ifMatch) {

        Reservation r = service.remplacer(agence, id, client(demande.client()), demande.personnes(), ifMatch);
        return ResponseEntity.ok().eTag(etag(r)).body(ReservationVue.depuis(r, base()));
    }

    @Operation(summary = "Annuler une réservation", description = "Effectue une annulation logique (204 No Content) et libère l'offre.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Réservation annulée"),
            @ApiResponse(responseCode = "401", description = "Authentification HTTP Basic requise"),
            @ApiResponse(responseCode = "403", description = "La réservation appartient à une autre agence"),
            @ApiResponse(responseCode = "404", description = "Réservation inconnue"),
            @ApiResponse(responseCode = "409", description = "Réservation déjà annulée")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> annuler(
            @Parameter(hidden = true) @RequestAttribute(AuthentificationInterceptor.ATTRIBUT_AGENCE) String agence,
            @PathVariable String id) {

        service.annuler(agence, id);
        return ResponseEntity.noContent().build();
    }
}
