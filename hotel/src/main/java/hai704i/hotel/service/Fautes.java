package hai704i.hotel.service;

/**
 Les fautes du métier. Le service les lève sans jamais nommer un code de statut :
 c'est api/GestionErreurs qui décide du code HTTP de chacune.

 - Correspondance de chaque code (et pourquoi pas le code voisin) :

 -  RequeteInvalide             400  la requête elle-même est mal formée (filtre illisible)
 -  NonAuthentifie              401  " je ne sais pas qui tu es " (+ WWW-Authenticate)
 -  AccesInterdit               403  " je sais qui tu es, mais tu n'es pas authorisé à faire cette action "
 -  OffreIntrouvable            404  l'URI désigne une offre qui n'existe pas
 -  ReservationIntrouvable      404  idem pour une réservation
 -  OffreIndisponible           409  demande valide, mais l'état courant s'y oppose
 -  ReservationDejaAnnulee      409  idem : on ne peut pas annuler/modifier deux fois
 -  PreconditionEchouee         412  If-Match fourni mais périmé
 -  OffreReferenceeInconnue     422  l'URI (/reservations) existe ; c'est la RÉFÉRENCE du corps qui ne mène nulle part
 -  CapaciteDepassee            422  corps lisible, valeur inacceptable
 -  CleIdempotenceReutilisee    422  même clé, autre demande : abus de la clé
 -  PreconditionRequise         428  If-Match absent alors qu'il est exigé

 */
public final class Fautes {

    private Fautes() { }

    public static class RequeteInvalide extends RuntimeException {
        public RequeteInvalide(String message) { super(message); }
    }

    public static class NonAuthentifie extends RuntimeException {
        public NonAuthentifie(String message) { super(message); }
    }

    public static class AccesInterdit extends RuntimeException {
        public AccesInterdit(String message) { super(message); }
    }

    public static class OffreIntrouvable extends RuntimeException {
        public OffreIntrouvable(String id) { super("aucune offre d'identifiant " + id); }
    }

    public static class ReservationIntrouvable extends RuntimeException {
        public ReservationIntrouvable(String id) { super("aucune réservation d'identifiant " + id); }
    }

    public static class OffreIndisponible extends RuntimeException {
        public OffreIndisponible(String id) { super("l'offre " + id + " est déjà réservée"); }
    }

    public static class ReservationDejaAnnulee extends RuntimeException {
        public ReservationDejaAnnulee(String id) { super("la réservation " + id + " est déjà annulée"); }
    }

    public static class PreconditionEchouee extends RuntimeException {
        public PreconditionEchouee(String message) { super(message); }
    }

    public static class PreconditionRequise extends RuntimeException {
        public PreconditionRequise(String message) { super(message); }
    }

    public static class OffreReferenceeInconnue extends RuntimeException {
        public OffreReferenceeInconnue(String id) { super("offreId : aucune offre d'identifiant " + id); }
    }

    public static class CapaciteDepassee extends RuntimeException {
        public CapaciteDepassee(int demandees, int capacite) {
            super("personnes : " + demandees + " demandées, la chambre en accueille " + capacite + " au plus");
        }
    }

    public static class CleIdempotenceReutilisee extends RuntimeException {
        public CleIdempotenceReutilisee() {
            super("cette clé d'idempotence a déjà servi pour une demande différente");
        }
    }
}
