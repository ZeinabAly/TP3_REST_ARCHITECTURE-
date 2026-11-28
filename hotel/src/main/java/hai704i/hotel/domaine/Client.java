package hai704i.hotel.domaine;

/**
 * Le voyageur : C'est une VALEUR (pas de cycle de vie, pas d'URI) :
 * elle est embarquée dans la réservation, ce n'est pas une ressource.
 */
public record Client(String nom, String courriel) { }
