package hai704i.hotel.depot.jpa.repository;

import hai704i.hotel.depot.ReservationDepot;
import hai704i.hotel.depot.jpa.entite.OffreEntite;
import hai704i.hotel.depot.jpa.entite.ReservationEntite;
import hai704i.hotel.domaine.Offre;
import hai704i.hotel.domaine.Reservation;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Réalisation JPA/H2 de {@link ReservationDepot}.
 *
 * <p>{@code @Transactional} au niveau de la classe : {@link #enregistrerAvecOffre} écrit la
 * réservation et l'offre dans UNE transaction, donc les deux ou aucune.
 */
@Repository
// [Bonus B - MySQL] JPA/H2 est actif par défaut, sauf si le profil "memoire" ou "mysql" est activé.
@Profile("!memoire & !mysql")
@Transactional
public class ReservationDepotJpa implements ReservationDepot {

    private final ReservationJpa reservations;
    private final OffreJpa offres;

    ReservationDepotJpa(ReservationJpa reservations, OffreJpa offres) {
        this.reservations = reservations;
        this.offres = offres;
    }

    @Override
    public Optional<Reservation> parId(String id) {
        return reservations.findById(id).map(ReservationEntite::vers);
    }

    @Override
    public Optional<Reservation> parCle(String agenceId, String cleIdempotence) {
        return reservations.findByAgenceIdAndCleIdempotence(agenceId, cleIdempotence)
                .map(ReservationEntite::vers);
    }

    @Override
    public Reservation enregistrer(Reservation reservation) {
        ReservationEntite entite = reservations.findById(reservation.id())
                .map(existante -> {
                    existante.majDepuis(reservation);
                    return existante;
                })
                .orElseGet(() -> ReservationEntite.depuis(reservation));
        return reservations.save(entite).vers();
    }

    @Override
    public Reservation enregistrerAvecOffre(Reservation reservation, Offre offre) {
        OffreEntite entiteOffre = offres.findById(offre.id())
                .map(existante -> {
                    existante.majDepuis(offre);
                    return existante;
                })
                .orElseGet(() -> OffreEntite.depuis(offre));
        offres.save(entiteOffre);
        return enregistrer(reservation);
    }

    @Override
    public long compter() {
        return reservations.count();
    }
}
