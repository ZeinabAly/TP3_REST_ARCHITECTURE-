package hai704i.comparateur.client;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
  Les représentations JSON de l'API de l'AGENCE, telles que le comparateur les lit et les écrit
  Réécrites ici (pas importées du projet agence) : seul le contrat HTTP est partagé
 */
public final class VuesAgence {

    private VuesAgence() { }

    // [Bonus E - Hypermédia] Ajout de 'methode' pour lire la méthode HTTP annoncée dans les liens d'action
    public record Lien(String href, String methode) {
        public Lien(String href) {
            this(href, null);
        }
    }

    public record HotelVue(String nom, String ville, int etoiles) { }

    public record ChambreVue(String numero, int capacite) { }

    public record PrixVue(BigDecimal montant, String devise) { }

    public record OffreVue(String id, HotelVue hotel, ChambreVue chambre, LocalDate dateDebut, LocalDate dateFin,
                           long nuits, PrixVue prix, boolean disponible, Map<String, Lien> liens) { }

    public record IncidentVue(String hotel, String nature, String detail) { }

    public record PageOffres(List<OffreVue> elements, long total, boolean partiel, List<IncidentVue> incidents,
                             Map<String, Lien> liens) { }

    public record ClientVue(String nom, String courriel) { }

    public record ReservationVue(String id, String offreId, ClientVue client, int personnes, String statut,
                                 Instant creeLe, Map<String, Lien> liens) { }

    public record DemandeReservation(String offreId, ClientVue client, int personnes) { }

    public record Modification(ClientVue client, int personnes) { }
}
