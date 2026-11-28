package hai704i.hotel.depot.jpa.repository;

import hai704i.hotel.depot.jpa.entite.OffreEntite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * Dépôt Spring Data : aucune implémentation à écrire.
 * Déclaré au premier niveau (une interface imbriquée ne serait pas découverte).
 */
public interface OffreJpa extends JpaRepository<OffreEntite, String> {

    @Query("select o from OffreEntite o "
            + "where o.debut >= :du and o.fin <= :au and o.capacite >= :personnes "
            + "order by o.debut, o.numeroChambre")
    List<OffreEntite> chercher(@Param("du") LocalDate du,
                               @Param("au") LocalDate au,
                               @Param("personnes") int personnes);

    /** Même requête, restreinte aux offres encore libres (deux requêtes statiques plutôt qu'un paramètre booléen). */
    @Query("select o from OffreEntite o "
            + "where o.debut >= :du and o.fin <= :au and o.capacite >= :personnes and o.disponible = true "
            + "order by o.debut, o.numeroChambre")
    List<OffreEntite> chercherDisponibles(@Param("du") LocalDate du,
                                          @Param("au") LocalDate au,
                                          @Param("personnes") int personnes);
}
