package hai704i.hotel.configuration;

import hai704i.hotel.depot.OffreDepot;
import hai704i.hotel.depot.ReservationDepot;
import hai704i.hotel.domaine.Offre;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 Peuple le catalogue au PREMIER démarrage seulement.

 <p>Les messages « Base initialisée » puis « Base déjà peuplée » sont la preuve de persistance
 du TP : au redémarrage, rien n'est recréé, les réservations d'avant sont toujours là.
 Pour repartir de zéro : supprimer le dossier /donnees
 */
@Component
public class Amorcage implements ApplicationRunner {

    private static final Logger JOURNAL = LoggerFactory.getLogger(Amorcage.class);

    private final HotelProprietes proprietes;
    private final OffreDepot offres;
    private final ReservationDepot reservations;

    Amorcage(HotelProprietes proprietes, OffreDepot offres, ReservationDepot reservations) {
        this.proprietes = proprietes;
        this.offres = offres;
        this.reservations = reservations;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (offres.compter() > 0) {
            JOURNAL.info("[{}] Base déjà peuplée : {} offre(s), {} réservation(s).",
                    proprietes.code(), offres.compter(), reservations.compter());
            return;
        }
        var catalogue = proprietes.catalogue();
        int numero = 1000;
        for (var chambre : proprietes.chambres()) {
            for (int i = 0; i < catalogue.creneaux(); i++) {
                LocalDate debut = catalogue.debut().plusDays((long) i * catalogue.nuits());
                LocalDate fin = debut.plusDays(catalogue.nuits());
                BigDecimal prix = chambre.prixNuit().multiply(BigDecimal.valueOf(catalogue.nuits()));
                // Les identifiants sont volontairement simples (O-1001...)
                offres.enregistrer(new Offre("O-" + (++numero), chambre.numero(), chambre.capacite(),
                        debut, fin, prix, true, 1));
            }
        }
        JOURNAL.info("[{}] Base initialisée : {} offre(s).", proprietes.code(), offres.compter());
    }
}
