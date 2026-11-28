package hai704i.hotel.depot.jpa.repository;

import hai704i.hotel.depot.OffreDepot;
import hai704i.hotel.depot.jpa.entite.OffreEntite;
import hai704i.hotel.domaine.Offre;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Réalisation JPA/H2 de {@link OffreDepot} (active par défaut).
 *
 * <p>C'est le SEUL endroit où le vocabulaire du métier ({@link Offre}) rencontre celui de
 * la persistance ({@link OffreEntite}).
 */
@Repository
// [Bonus B - MySQL] JPA/H2 est actif par défaut, sauf si le profil "memoire" ou "mysql" est activé.
@Profile("!memoire & !mysql")
@Transactional
public class OffreDepotJpa implements OffreDepot {

    private final OffreJpa jpa;

    OffreDepotJpa(OffreJpa jpa) {
        this.jpa = jpa;
    }

    @Override
    public List<Offre> chercher(LocalDate du, LocalDate au, int personnes, boolean disponiblesSeulement) {
        List<OffreEntite> trouvees = disponiblesSeulement
                ? jpa.chercherDisponibles(du, au, personnes)
                : jpa.chercher(du, au, personnes);
        return trouvees.stream().map(OffreEntite::vers).toList();
    }

    @Override
    public Optional<Offre> parId(String id) {
        return jpa.findById(id).map(OffreEntite::vers);
    }

    @Override
    public Offre enregistrer(Offre offre) {
        OffreEntite entite = jpa.findById(offre.id())
                .map(existante -> {
                    existante.majDepuis(offre);
                    return existante;
                })
                .orElseGet(() -> OffreEntite.depuis(offre));
        return jpa.save(entite).vers();
    }

    @Override
    public long compter() {
        return jpa.count();
    }
}
