package hai704i.hotel.depot;

import hai704i.hotel.domaine.Offre;
import hai704i.hotel.domaine.Reservation;

import java.util.Optional;

/**
 * Frontière de persistance des réservations.
 *
 * <p>{@link #enregistrerAvecOffre} existe parce que réserver (ou annuler) change DEUX choses
 * qui doivent réussir ou échouer ensemble : la réservation et la disponibilité de l'offre.
 * La frontière transactionnelle est donc placée ICI, dans le dépôt, et non dans le métier.
 */
public interface ReservationDepot {

    Optional<Reservation> parId(String id);

    /** Retrouve une réservation par (agence, clé d'idempotence) : c'est ce qui détecte un rejeu. */
    Optional<Reservation> parCle(String agenceId, String cleIdempotence);

    /** Enregistre la réservation seule (modification). */
    Reservation enregistrer(Reservation reservation);

    /** Enregistre atomiquement la réservation ET l'offre (création, annulation). */
    Reservation enregistrerAvecOffre(Reservation reservation, Offre offre);

    long compter();
}
