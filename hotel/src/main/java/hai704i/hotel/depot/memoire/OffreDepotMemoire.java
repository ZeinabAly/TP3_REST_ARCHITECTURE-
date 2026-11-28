package hai704i.hotel.depot.memoire;

import hai704i.hotel.depot.OffreDepot;
import hai704i.hotel.domaine.Offre;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Échafaudage : une Map. Activé par {@code --spring.profiles.active=memoire}. */
@Repository
@Profile("memoire")
public class OffreDepotMemoire implements OffreDepot {

    private final Map<String, Offre> contenu = new ConcurrentHashMap<>();

    @Override
    public List<Offre> chercher(LocalDate du, LocalDate au, int personnes, boolean disponiblesSeulement) {
        return contenu.values().stream()
                .filter(o -> !o.debut().isBefore(du) && !o.fin().isAfter(au))
                .filter(o -> o.capacite() >= personnes)
                .filter(o -> !disponiblesSeulement || o.disponible())
                .sorted(Comparator.comparing(Offre::debut).thenComparing(Offre::numeroChambre))
                .toList();
    }

    @Override
    public Optional<Offre> parId(String id) {
        return Optional.ofNullable(contenu.get(id));
    }

    @Override
    public Offre enregistrer(Offre offre) {
        contenu.put(offre.id(), offre);
        return offre;
    }

    @Override
    public long compter() {
        return contenu.size();
    }
}
