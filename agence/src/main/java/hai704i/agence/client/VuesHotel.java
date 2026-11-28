package hai704i.agence.client;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 Les représentations JSON de l'API de l'HÔTEL, telles que l'agence les lit et les écrit
 */
public final class VuesHotel {

    private VuesHotel() { }

    public record Lien(String href) { }

    public record HotelVue(String nom, String ville, int etoiles) { }

    public record ChambreVue(String numero, int capacite) { }

    public record PrixVue(BigDecimal montant, String devise) { }

    public record OffreVue(String id, HotelVue hotel, ChambreVue chambre, LocalDate dateDebut, LocalDate dateFin,
                           long nuits, PrixVue prix, boolean disponible, Map<String, Lien> liens) { }

    /** L'enveloppe de collection de l'hôtel. */
    public record PageOffres(List<OffreVue> elements, int page, int taille, long total, Map<String, Lien> liens) { }

    public record ClientVue(String nom, String courriel) { }

    public record ReservationVue(String id, String offreId, ClientVue client, int personnes, String statut,
                                 Instant creeLe, Map<String, Lien> liens) { }

    public record DemandeReservation(String offreId, ClientVue client, int personnes) { }

    public record Modification(ClientVue client, int personnes) { }
}
