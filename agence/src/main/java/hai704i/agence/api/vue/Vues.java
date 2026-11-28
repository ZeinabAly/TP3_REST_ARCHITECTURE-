package hai704i.agence.api.vue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import hai704i.agence.service.Modele.Incident;
import hai704i.agence.service.Modele.OffreAgence;
import hai704i.agence.service.Modele.ReservationAgence;

/**
 Les REPRÉSENTATIONS de l'API de l'agence : ce qui circule entre l'agence et le comparateur.
 */
public final class Vues {

    private Vues() { }

    // [Bonus E - Hypermédia] Ajout de 'methode' (omis en JSON si null via NON_NULL) et d'un constructeur à 1 argument.
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LienVue(String href, String methode) {

        public LienVue(String href) {
            this(href, null);
        }
    }

    public record HotelVue(String nom, String ville, int etoiles) { }

    public record ChambreVue(String numero, int capacite) { }

    public record PrixVue(BigDecimal montant, String devise) { }

    public record OffreVue(String id, HotelVue hotel, ChambreVue chambre, LocalDate dateDebut, LocalDate dateFin,
                           long nuits, PrixVue prix, boolean disponible, Map<String, LienVue> liens) {

        public static OffreVue depuis(OffreAgence o, String base) {
            String self = base + "/api/v1/offres/" + o.id();
            // [Bonus E - Hypermédia] Utilisation d'une LinkedHashMap et exposition de 'reserver' (POST) si disponible.
            Map<String, LienVue> liens = new LinkedHashMap<>();
            liens.put("self", new LienVue(self));
            liens.put("photo", new LienVue(self + "/photo"));
            if (o.disponible()) {
                liens.put("reserver", new LienVue(base + "/api/v1/reservations", "POST"));
            }
            return new OffreVue(o.id(), new HotelVue(o.hotelNom(), o.ville(), o.etoiles()),
                    new ChambreVue(o.chambre(), o.capacite()), o.debut(), o.fin(), o.nuits(),
                    new PrixVue(o.prix(), "EUR"), o.disponible(),
                    Collections.unmodifiableMap(liens));
        }
    }

    public record IncidentVue(String hotel, String nature, String detail) {

        public static IncidentVue depuis(Incident i) {
            return new IncidentVue(i.hotel(), i.nature().name(), i.detail());
        }
    }

    /**
      L'enveloppe de recherche : dit d'un coup d'oeil si la liste est complète
     */
    public record PageOffresVue(List<OffreVue> elements, long total, boolean partiel, List<IncidentVue> incidents,
                                Map<String, LienVue> liens) { }

    public record ClientVue(
            @NotBlank(message = "le nom est obligatoire")
            @Size(max = 80, message = "le nom ne doit pas dépasser 80 caractères")
            String nom,

            @NotBlank(message = "le courriel est obligatoire")
            @Email(message = "courriel invalide")
            @Size(max = 120, message = "le courriel ne doit pas dépasser 120 caractères")
            String courriel) { }

    public record DemandeReservationVue(
            @NotBlank(message = "l'identifiant de l'offre est obligatoire") String offreId,
            @NotNull(message = "le client est obligatoire") @Valid ClientVue client,
            @Min(value = 1, message = "au moins une personne") int personnes) { }

    public record ModificationVue(
            @NotNull(message = "le client est obligatoire") @Valid ClientVue client,
            @Min(value = 1, message = "au moins une personne") int personnes) { }

    public record ReservationVue(String id, String offreId, ClientVue client, int personnes, String statut,
                                 Instant creeLe, Map<String, LienVue> liens) {

        public static ReservationVue depuis(ReservationAgence r, String base) {
            String self = base + "/api/v1/reservations/" + r.id();

            /** [Bonus E - Hypermédia] Exposition conditionnelle de 'modifier' (PUT) et 'annuler' (DELETE)
             uniquement lorsque le statut de la réservation n'est pas "ANNULEE" */
            Map<String, LienVue> liens = new LinkedHashMap<>();
            liens.put("self", new LienVue(self));
            liens.put("offre", new LienVue(base + "/api/v1/offres/" + r.offreId()));
            if (!"ANNULEE".equalsIgnoreCase(r.statut())) {
                liens.put("modifier", new LienVue(self, "PUT"));
                liens.put("annuler", new LienVue(self, "DELETE"));
            }
            return new ReservationVue(r.id(), r.offreId(), new ClientVue(r.client().nom(), r.client().courriel()),
                    r.personnes(), r.statut(), r.creeLe(),
                    Collections.unmodifiableMap(liens));
        }
    }
}
