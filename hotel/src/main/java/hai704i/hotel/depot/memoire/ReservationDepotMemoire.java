package hai704i.hotel.depot.memoire;

import hai704i.hotel.depot.ReservationDepot;
import hai704i.hotel.domaine.Offre;
import hai704i.hotel.domaine.Reservation;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Échafaudage : une Map. Partage l'état des offres avec {@link OffreDepotMemoire}. */
@Repository
@Profile("memoire")
public class ReservationDepotMemoire implements ReservationDepot {

    private final Map<String, Reservation> contenu = new ConcurrentHashMap<>();
    private final OffreDepotMemoire offres;

    ReservationDepotMemoire(OffreDepotMemoire offres) {
        this.offres = offres;
    }

    @Override
    public Optional<Reservation> parId(String id) {
        return Optional.ofNullable(contenu.get(id));
    }

    @Override
    public Optional<Reservation> parCle(String agenceId, String cleIdempotence) {
        return contenu.values().stream()
                .filter(r -> r.agenceId().equals(agenceId) && cleIdempotence.equals(r.cleIdempotence()))
                .findFirst();
    }

    @Override
    public Reservation enregistrer(Reservation reservation) {
        contenu.put(reservation.id(), reservation);
        return reservation;
    }

    @Override
    public synchronized Reservation enregistrerAvecOffre(Reservation reservation, Offre offre) {
        offres.enregistrer(offre);
        contenu.put(reservation.id(), reservation);
        return reservation;
    }

    @Override
    public long compter() {
        return contenu.size();
    }
}
