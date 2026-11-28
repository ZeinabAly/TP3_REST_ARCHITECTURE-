package hai704i.agence.service;

import java.util.List;

import hai704i.agence.service.Modele.Incident;
import hai704i.agence.service.Modele.Nature;

/**
 Les fautes que l'AGENCE rend à son appelant (le comparateur). La couche api les traduit en
 codes HTTP
 */
public final class FautesAgence {

    private FautesAgence() { }

    public static class RequeteInvalide extends RuntimeException {
        public RequeteInvalide(String message) { super(message); }
    }

    public static class OffreInconnue extends RuntimeException {
        public OffreInconnue(String id) { super("aucune offre d'identifiant " + id); }
    }

    public static class ReservationInconnue extends RuntimeException {
        public ReservationInconnue(String id) { super("aucune réservation d'identifiant " + id); }
    }

    /** L'hôtel a refusé pour une raison métier (offre prise, condition périmée...) : sa décision est relayée telle quelle. */
    public static class RefusMetier extends RuntimeException {
        private final int statut;
        private final String hotel;

        public RefusMetier(int statut, String hotel, String detail) {
            super(detail);
            this.statut = statut;
            this.hotel = hotel;
        }

        public int statut() { return statut; }

        public String hotel() { return hotel; }
    }

    /**
      L'amont n'a pas pu répondre : un hôtel (écriture, lecture ciblée) ou TOUS les hôtels (recherche).
      Le code rendu dit que c'est en amont : 504 si tout le monde a été trop lent, 502 sinon.
     */
    public static class AmontIndisponible extends RuntimeException {
        private final List<Incident> incidents;

        public AmontIndisponible(List<Incident> incidents) {
            super(resume(incidents));
            this.incidents = List.copyOf(incidents);
        }

        public List<Incident> incidents() { return incidents; }

        /** Délai dépassé partout (vrai) ou défaillance d'une autre nature (faux) */
        public boolean delaiDepasse() {
            return !incidents.isEmpty() && incidents.stream().allMatch(i -> i.nature() == Nature.LENT);
        }

        private static String resume(List<Incident> incidents) {
            if (incidents.size() == 1) {
                Incident i = incidents.get(0);
                return "hôtel « " + i.hotel() + " » : " + i.nature() + " (" + i.detail() + ")";
            }
            return "aucun des " + incidents.size() + " hôtels n'a pu répondre";
        }
    }
}
