package hai704i.hotel.depot.jpa.repository;

import hai704i.hotel.depot.jpa.entite.ReservationEntite;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Dépôt Spring Data : la requête se déduit du nom de la méthode. */
public interface ReservationJpa extends JpaRepository<ReservationEntite, String> {

    Optional<ReservationEntite> findByAgenceIdAndCleIdempotence(String agenceId, String cleIdempotence);
}
