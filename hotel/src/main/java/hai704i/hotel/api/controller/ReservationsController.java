package hai704i.hotel.api.controller;

import hai704i.hotel.api.securite.AuthentificationInterceptor;
import hai704i.hotel.api.vue.ClientVue;
import hai704i.hotel.api.vue.DemandeReservationVue;
import hai704i.hotel.api.vue.ModificationReservationVue;
import hai704i.hotel.api.vue.ReservationVue;
import hai704i.hotel.domaine.Client;
import hai704i.hotel.domaine.Reservation;
import hai704i.hotel.service.ServiceReservations;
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

    @PostMapping
    public ResponseEntity<ReservationVue> creer(
            @RequestAttribute(AuthentificationInterceptor.ATTRIBUT_AGENCE) String agence,
            @Valid @RequestBody DemandeReservationVue demande,
            @RequestHeader(name = "Idempotency-Key", required = false) String cle) {

        var creation = service.creer(agence, demande.offreId(), client(demande.client()),
                demande.personnes(), cle);
        Reservation r = creation.reservation();
        ReservationVue vue = ReservationVue.depuis(r, base());
        // Location est construite par le SERVEUR : le client ne choisit pas l'URI de ce qui est créé.
        URI emplacement = URI.create(base() + "/api/v1/reservations/" + r.id());

        if (creation.rejeu()) {
            // Rien n'a été créé : 200, pas 201. C'est ce qui rend l'écriture sûre à réémettre.
            return ResponseEntity.ok()
                    .location(emplacement)
                    .eTag(etag(r))
                    .header("Idempotent-Replay", "true")
                    .body(vue);
        }
        return ResponseEntity.created(emplacement).eTag(etag(r)).body(vue);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ReservationVue> une(
            @RequestAttribute(AuthentificationInterceptor.ATTRIBUT_AGENCE) String agence,
            @PathVariable String id) {

        Reservation r = service.lire(agence, id);
        return ResponseEntity.ok().eTag(etag(r)).body(ReservationVue.depuis(r, base()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ReservationVue> remplacer(
            @RequestAttribute(AuthentificationInterceptor.ATTRIBUT_AGENCE) String agence,
            @PathVariable String id,
            @Valid @RequestBody ModificationReservationVue demande,
            @RequestHeader(name = "If-Match", required = false) String ifMatch) {

        Reservation r = service.remplacer(agence, id, client(demande.client()), demande.personnes(), ifMatch);
        return ResponseEntity.ok().eTag(etag(r)).body(ReservationVue.depuis(r, base()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> annuler(
            @RequestAttribute(AuthentificationInterceptor.ATTRIBUT_AGENCE) String agence,
            @PathVariable String id) {

        service.annuler(agence, id);
        return ResponseEntity.noContent().build();
    }
}
