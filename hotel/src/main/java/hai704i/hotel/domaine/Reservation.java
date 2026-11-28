package hai704i.hotel.domaine;

import java.time.Instant;

/**
 * Une réservation, faite par une agence pour un client sur une offre.
 *
 * <p>{@code cleIdempotence} et {@code empreinte} sont conservées AVEC la réservation :
 * c'est ce qui permet de reconnaître un rejeu même après un redémarrage du service.
 * {@code empreinte} résume la demande d'origine ; une même clé avec une autre demande
 * est une erreur du client, pas un rejeu.
 */
public record Reservation(String id,
                          String offreId,
                          String agenceId,
                          Client client,
                          int personnes,
                          StatutReservation statut,
                          Instant creeLe,
                          int version,
                          String cleIdempotence,
                          String empreinte) {

    public boolean estAnnulee() {
        return statut == StatutReservation.ANNULEE;
    }

    /** Remplacement des champs modifiables (PUT). */
    public Reservation modifiee(Client nouveauClient, int nouvellesPersonnes) {
        return new Reservation(id, offreId, agenceId, nouveauClient, nouvellesPersonnes,
                statut, creeLe, version + 1, cleIdempotence, empreinte);
    }

    /** Annulation logique (DELETE) : la réservation n'est pas effacée. */
    public Reservation annulee() {
        return new Reservation(id, offreId, agenceId, client, personnes,
                StatutReservation.ANNULEE, creeLe, version + 1, cleIdempotence, empreinte);
    }
}
