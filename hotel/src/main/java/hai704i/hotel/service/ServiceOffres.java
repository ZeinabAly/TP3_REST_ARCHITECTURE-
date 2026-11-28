package hai704i.hotel.service;

import hai704i.hotel.depot.OffreDepot;
import hai704i.hotel.domaine.InfoHotel;
import hai704i.hotel.domaine.Offre;
import hai704i.hotel.service.Fautes.OffreIntrouvable;
import hai704i.hotel.service.Fautes.RequeteInvalide;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

/**
 Lecture des offres. Aucune annotation web
 */
@Service
public class ServiceOffres {

    // Bornes qui remplacent un filtre absent : évitent de manipuler des null dans la requête.
    private static final LocalDate DEBUT_MIN = LocalDate.of(1900, 1, 1);
    private static final LocalDate FIN_MAX = LocalDate.of(2999, 12, 31);

    private final OffreDepot offres;
    private final InfoHotel hotel;

    ServiceOffres(OffreDepot offres, InfoHotel hotel) {
        this.offres = offres;
        this.hotel = hotel;
    }

    /**
     Les offres DISPONIBLES dont la période tient dans [du, au].
     Une ville différente de celle de l'hôtel donne une liste vide
     */
    public List<Offre> chercher(String ville, LocalDate du, LocalDate au, int personnes) {
        if (personnes < 1) {
            throw new RequeteInvalide("personnes : doit être au moins 1");
        }
        if (du != null && au != null && !du.isBefore(au)) {
            throw new RequeteInvalide("du doit être strictement avant au");
        }
        if (ville != null && !ville.isBlank() && !ville.trim().equalsIgnoreCase(hotel.ville())) {
            return List.of();
        }
        return offres.chercher(du == null ? DEBUT_MIN : du, au == null ? FIN_MAX : au, personnes, true);
    }

    /** Une offre, disponible ou non */
    public Offre parId(String id) {
        return offres.parId(id).orElseThrow(() -> new OffreIntrouvable(id));
    }
}
