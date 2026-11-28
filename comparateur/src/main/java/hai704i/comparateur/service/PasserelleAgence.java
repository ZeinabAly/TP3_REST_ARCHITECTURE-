package hai704i.comparateur.service;

import hai704i.comparateur.service.Modele.*;

/**
 Le PORT vers UNE agence : ce dont le comparateur a besoin, sans dire comment on l'obtient.
 */
public interface PasserelleAgence {

    RechercheAgence rechercher(Critere critere);

    /** Une offre précise, relue maintenant : prix et disponibilité ont pu changer depuis la recherche */
    OffreAgence offre(String idOffre);

    Photo photo(String idOffre);

    /** @param cle clé d'idempotence, générée par le comparateur et transmise jusqu'à l'hôtel */
    EcritureAgence reserver(String idOffre, Client client, int personnes, String cle);

    LectureAgence lire(String idReservation);

    EcritureAgence modifier(String idReservation, Client client, int personnes, String etag);

    void annuler(String idReservation);
}
