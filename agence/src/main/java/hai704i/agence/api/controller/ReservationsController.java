package hai704i.agence.api.controller;

import java.net.URI;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import jakarta.validation.Valid;

import hai704i.agence.api.vue.Vues.ClientVue;
import hai704i.agence.api.vue.Vues.DemandeReservationVue;
import hai704i.agence.api.vue.Vues.ModificationVue;
import hai704i.agence.api.vue.Vues.ReservationVue;
import hai704i.agence.service.Modele.Client;
import hai704i.agence.service.Modele.Ecriture;
import hai704i.agence.service.Modele.Lecture;
import hai704i.agence.service.ServiceAgence;

// [Bonus C - OpenAPI] Documentation Swagger des opérations sur les réservations côté agence.
@Tag(name = "Réservations", description = "Création, consultation, modification et annulation des réservations")
@RestController
@RequestMapping("/api/v1/reservations")
public class ReservationsController {

    private final ServiceAgence agence;

    ReservationsController(ServiceAgence agence) {
        this.agence = agence;
    }

    private static String base() {
        return ServletUriComponentsBuilder.fromCurrentContextPath().toUriString();
    }

    private static Client client(ClientVue v) {
        return new Client(v.nom().trim(), v.courriel().trim());
    }

    @Operation(summary = "Créer une réservation", description = "Réserve une offre auprès de l'hôtel concerné avec support de l'idempotence (Idempotency-Key).")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Réservation créée"),
            @ApiResponse(responseCode = "200", description = "Rejeu idempotent détecté (réservation déjà créée)"),
            @ApiResponse(responseCode = "409", description = "Offre déjà réservée (conflit)"),
            @ApiResponse(responseCode = "422", description = "Données invalides ou capacité dépassée")
    })
    @PostMapping
    public ResponseEntity<ReservationVue> creer(
            @Valid @RequestBody DemandeReservationVue demande,
            @RequestHeader(name = "Idempotency-Key", required = false) String cle) {

        Ecriture e = agence.reserver(demande.offreId(), client(demande.client()), demande.personnes(), cle);
        ReservationVue vue = ReservationVue.depuis(e.reservation(), base());
        URI emplacement = URI.create(base() + "/api/v1/reservations/" + e.reservation().id());

        ResponseEntity.BodyBuilder reponse = e.rejeu()
                ? ResponseEntity.ok().location(emplacement).header("Idempotent-Replay", "true")
                : ResponseEntity.created(emplacement);
        if (e.etag() != null) {
            reponse.eTag(e.etag());
        }
        return reponse.body(vue);
    }

    @Operation(summary = "Consulter une réservation")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Réservation trouvée"),
            @ApiResponse(responseCode = "404", description = "Réservation inconnue")
    })
    @GetMapping("/{id}")
    public ResponseEntity<ReservationVue> une(@PathVariable String id) {
        Lecture l = agence.lire(id);
        ResponseEntity.BodyBuilder reponse = ResponseEntity.ok();
        if (l.etag() != null) {
            reponse.eTag(l.etag());
        }
        return reponse.body(ReservationVue.depuis(l.reservation(), base()));
    }

    @Operation(summary = "Modifier une réservation", description = "Met à jour le client ou le nombre de personnes sous contrôle de version optimiste (If-Match).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Réservation modifiée"),
            @ApiResponse(responseCode = "404", description = "Réservation inconnue"),
            @ApiResponse(responseCode = "409", description = "Réservation déjà annulée"),
            @ApiResponse(responseCode = "412", description = "Version périmée (ETag If-Match non concordant)"),
            @ApiResponse(responseCode = "428", description = "En-tête If-Match manquant")
    })
    @PutMapping("/{id}")
    public ResponseEntity<ReservationVue> remplacer(
            @PathVariable String id,
            @Valid @RequestBody ModificationVue demande,
            @RequestHeader(name = "If-Match", required = false) String ifMatch) {

        Ecriture e = agence.modifier(id, client(demande.client()), demande.personnes(), ifMatch);
        ResponseEntity.BodyBuilder reponse = ResponseEntity.ok();
        if (e.etag() != null) {
            reponse.eTag(e.etag());
        }
        return reponse.body(ReservationVue.depuis(e.reservation(), base()));
    }

    @Operation(summary = "Annuler une réservation")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Réservation annulée"),
            @ApiResponse(responseCode = "404", description = "Réservation inconnue"),
            @ApiResponse(responseCode = "409", description = "Réservation déjà annulée")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> annuler(@PathVariable String id) {
        agence.annuler(id);
        return ResponseEntity.noContent().build();
    }
}
