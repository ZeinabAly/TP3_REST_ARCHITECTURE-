package hai704i.hotel.service;

/** Fabrique les identifiants de réservation. Une interface pour pouvoir fixer les valeurs dans les tests. */
public interface GenerateurId {

    String suivant();
}
