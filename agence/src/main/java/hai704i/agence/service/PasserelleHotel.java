package hai704i.agence.service;

import java.util.List;

import hai704i.agence.service.Modele.Client;
import hai704i.agence.service.Modele.Critere;
import hai704i.agence.service.Modele.EcritureHotel;
import hai704i.agence.service.Modele.LectureHotel;
import hai704i.agence.service.Modele.OffreHotel;
import hai704i.agence.service.Modele.Photo;

/**
 Le PORT vers un hôtel : ce dont l'agence a besoin, sans dire comment on l'obtient.
 */
public interface PasserelleHotel {

    List<OffreHotel> rechercher(Critere critere);

    OffreHotel offre(String idOffre);

    Photo photo(String idOffre);

    /** @param cle clé d'idempotence reçue du comparateur, transmise telle quelle (peut être null) */
    EcritureHotel reserver(String idOffre, Client client, int personnes, String cle);

    LectureHotel lire(String idReservation);

    /** @param etag condition If-Match reçue du comparateur, transmise telle quelle */
    EcritureHotel modifier(String idReservation, Client client, int personnes, String etag);

    void annuler(String idReservation);
}
