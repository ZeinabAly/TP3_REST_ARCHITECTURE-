package hai704i.hotel.domaine;

/** Le cycle de vie d'une réservation. L'annulation est LOGIQUE : la réservation reste lisible. */
public enum StatutReservation {
    CONFIRMEE,
    ATTENTE,
    ANNULEE
}
