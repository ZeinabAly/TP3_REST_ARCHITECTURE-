package hai704i.agence.api.vue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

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

    public record LienVue(String href) { }

    public record HotelVue(String nom, String ville, int etoiles) { }

    public record ChambreVue(String numero, int capacite) { }

    public record PrixVue(BigDecimal montant, String devise) { }

    public record OffreVue(String id, HotelVue hotel, ChambreVue chambre, LocalDate dateDebut, LocalDate dateFin,
                           long nuits, PrixVue prix, boolean disponible, Map<String, LienVue> liens) {

        public static OffreVue depuis(OffreAgence o, String base) {
            String self = base + "/api/v1/offres/" + o.id();
            return new OffreVue(o.id(), new HotelVue(o.hotelNom(), o.ville(), o.etoiles()),
                    new ChambreVue(o.chambre(), o.capacite()), o.debut(), o.fin(), o.nuits(),
                    new PrixVue(o.prix(), "EUR"), o.disponible(),
                    Map.of("self", new LienVue(self), "photo", new LienVue(self + "/photo")));
        }
    }

    public record IncidentVue(String hotel, String nature, String detail) {

        public static IncidentVue depuis(Incident i) {
            return new IncidentVue(i.hotel(), i.nature().name(), i.detail());
        }
    }

    /**
     * L'enveloppe de recherche : dit d'un coup d'oeil si la liste est complète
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
            return new ReservationVue(r.id(), r.offreId(), new ClientVue(r.client().nom(), r.client().courriel()),
                    r.personnes(), r.statut(), r.creeLe(),
                    Map.of("self", new LienVue(base + "/api/v1/reservations/" + r.id()),
                            "offre", new LienVue(base + "/api/v1/offres/" + r.offreId())));
        }
    }
}
