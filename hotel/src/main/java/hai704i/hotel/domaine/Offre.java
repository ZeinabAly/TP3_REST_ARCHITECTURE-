package hai704i.hotel.domaine;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Une offre : une chambre proposée sur une période fixe, à un prix total
 *
 * <p>Type du MÉTIER : immuable, sans annotation, ni JSON ni JPA.
 * Réserver ou annuler ne modifie pas l'objet : cela en produit un nouveau
 * dont la {@code version} a augmenté (elle sert d'ETag).
 */
public record Offre(String id,
                    String numeroChambre,
                    int capacite,
                    LocalDate debut,
                    LocalDate fin,
                    BigDecimal prixTotal,
                    boolean disponible,
                    int version) {

    public long nuits() {
        return ChronoUnit.DAYS.between(debut, fin);
    }

    /** L'offre vient d'être réservée. */
    public Offre prise() {
        return new Offre(id, numeroChambre, capacite, debut, fin, prixTotal, false, version + 1);
    }

    /** La réservation a été annulée : l'offre redevient disponible. */
    public Offre liberee() {
        return new Offre(id, numeroChambre, capacite, debut, fin, prixTotal, true, version + 1);
    }
}
