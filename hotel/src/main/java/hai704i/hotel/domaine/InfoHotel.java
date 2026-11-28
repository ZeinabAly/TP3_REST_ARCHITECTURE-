package hai704i.hotel.domaine;

/** Ce qui identifie l'hôtel lui-même (configurable : deux instances = deux hôtels différents). */
public record InfoHotel(String code, String nom, String ville, int etoiles) { }
