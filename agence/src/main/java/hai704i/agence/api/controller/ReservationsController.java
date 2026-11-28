package hai704i.agence.api.controller;

import java.net.URI;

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

/**
  Les réservations de l'agence : un RELAIS vers l'hôtel concerné.

  Les en-têtes qui portent une garantie (Idempotency-Key, If-Match) sont transmis tels quels :
  c'est l'hôtel qui détient l'état (la réservation, sa version) et qui tranche. L'agence ne les réinterprète pas.
  Le ETag rendu est celui de l'hôtel.

 */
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

    @GetMapping("/{id}")
    public ResponseEntity<ReservationVue> une(@PathVariable String id) {
        Lecture l = agence.lire(id);
        ResponseEntity.BodyBuilder reponse = ResponseEntity.ok();
        if (l.etag() != null) {
            reponse.eTag(l.etag());
        }
        return reponse.body(ReservationVue.depuis(l.reservation(), base()));
    }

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

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> annuler(@PathVariable String id) {
        agence.annuler(id);
        return ResponseEntity.noContent().build();
    }
}
