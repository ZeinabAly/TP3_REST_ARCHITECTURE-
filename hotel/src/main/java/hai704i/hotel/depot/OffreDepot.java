package hai704i.hotel.depot;

import hai704i.hotel.domaine.Offre;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Frontière de persistance des offres.
 *
 * <p>Le métier ne voit que cette interface. Deux réalisations existent :
 * {@code depot.memoire} (échafaudage pour régler le HTTP sans base) et
 * {@code depot.jpa} (application finale, H2). Une troisième (MySQL/MongoDB) se brancherait
 * ici sans toucher au reste.
 */
public interface OffreDepot {

    /** Offres dont la période tient dans [du, au], de capacité suffisante, triées par date puis chambre. */
    List<Offre> chercher(LocalDate du, LocalDate au, int personnes, boolean disponiblesSeulement);

    Optional<Offre> parId(String id);

    Offre enregistrer(Offre offre);

    long compter();
}
