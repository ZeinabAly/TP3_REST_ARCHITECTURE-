package hai704i.hotel.api.vue;

import hai704i.hotel.domaine.InfoHotel;
import hai704i.hotel.domaine.Offre;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/**
 La REPRÉSENTATION d'une offre : ce qui circule sur le réseau
 */
public record OffreVue(String id,
                       HotelVue hotel,
                       ChambreVue chambre,
                       LocalDate dateDebut,
                       LocalDate dateFin,
                       long nuits,
                       PrixVue prix,
                       boolean disponible,
                       Map<String, LienVue> liens) {

    public record HotelVue(String nom, String ville, int etoiles) { }

    public record ChambreVue(String numero, int capacite) { }

    public record PrixVue(BigDecimal montant, String devise) { }

    public static OffreVue depuis(Offre o, InfoHotel h, String base) {
        String self = base + "/api/v1/offres/" + o.id();
        return new OffreVue(o.id(),
                new HotelVue(h.nom(), h.ville(), h.etoiles()),
                new ChambreVue(o.numeroChambre(), o.capacite()),
                o.debut(), o.fin(), o.nuits(),
                new PrixVue(o.prixTotal(), "EUR"),
                o.disponible(),
                Map.of("self", new LienVue(self), "photo", new LienVue(self + "/photo")));
    }
}
