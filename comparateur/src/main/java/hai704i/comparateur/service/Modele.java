package hai704i.comparateur.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 Le vocabulaire MÉTIER du comparateur. Ni annotations ni types HTTP
 */
public final class Modele {

    private Modele() { }

    public record Critere(String ville, LocalDate du, LocalDate au, int personnes) { }

    public record Client(String nom, String courriel) { }

    // ---- ce que rend UNE agence ----------------------------------------------------------------------------

    public record OffreAgence(String id, String hotelNom, String ville, int etoiles, String chambre, int capacite,
                              LocalDate debut, LocalDate fin, long nuits, BigDecimal prix, boolean disponible) { }

    /** La réponse d'une agence à une recherche : ses offres et les incidents qu'ELLE a constatés chez ses hôtels. */
    public record RechercheAgence(List<OffreAgence> offres, List<String> incidentsHotels) { }

    public record ReservationAgence(String id, String offreId, Client client, int personnes, String statut,
                                    Instant creeLe) { }

    // [Bonus E - Hypermédia] Ajout des 'actions' disponibles (ex: "modifier", "annuler") extraites des liens HATEOAS
    public record LectureAgence(ReservationAgence reservation, String etag, Set<String> actions) {
        public LectureAgence(ReservationAgence reservation, String etag) {
            this(reservation, etag, Set.of());
        }
        public LectureAgence {
            actions = actions == null ? Set.of() : Set.copyOf(actions);
        }
    }

    public record EcritureAgence(ReservationAgence reservation, boolean rejeu, String etag) { }

    public record Photo(byte[] octets, String type, String etag) { }

    // ---- ce que rend le comparateur ----------------------------------------------------------------------------

    /** Le prix d'UNE agence pour une chambre. */
    public record Proposition(String agence, String offreId, BigDecimal prix) { }

    /** Une chambre sur une période, avec le prix de chaque agence qui la propose (la moins chère d'abord) */
    public record OffreComparee(String hotelNom, String ville, int etoiles, String chambre, int capacite,
                                LocalDate debut, LocalDate fin, long nuits, List<Proposition> propositions) {

        public Proposition meilleure() {
            return propositions.get(0);
        }
    }

    /** Ce qui a mal tourné chez UNE agence. */
    public enum Nature {
        /** Rien n'écoute : une panne, pas une décision */
        INJOIGNABLE,
        /** L'agence n'a pas répondu dans le délai */
        LENT,
        /** L'agence a répondu par une erreur serveur : le défaut est chez elle */
        ERREUR_AGENCE,
        /** L'agence est vivante mais ses hôtels ne répondent pas (502/504 de sa part) */
        AMONT_INDISPONIBLE,
        /** L'agence a répondu quelque chose d'illisible ou d'inattendu. */
        REPONSE_INATTENDUE,
        /** L'agence a répondu, mais certains de ses hôtels n'ont pas répondu : les offres sont incomplètes */
        RESULTAT_PARTIEL
    }

    public record Incident(String agence, Nature nature, String detail) { }

    /** Une comparaison : les offres obtenues ET ce qui manque. Jamais une liste silencieusement incomplète. */
    public record Comparaison(List<OffreComparee> offres, List<Incident> incidents) { }

    /** Une réservation vue du comparateur : sa référence dit AUSSI quelle agence l'a prise. */
    public record Reservation(String reference, String agence, String offreId, Client client, int personnes,
                              String statut, Instant creeLe) { }

    // [Bonus E - Hypermédia] Exposition des 'actions' hypermédias à la couche présentation (Console / GUI).
    public record Lecture(Reservation reservation, String etag, Set<String> actions) {
        public Lecture(Reservation reservation, String etag) {
            this(reservation, etag, Set.of());
        }
        public Lecture {
            actions = actions == null ? Set.of() : Set.copyOf(actions);
        }
    }

    public record Ecriture(Reservation reservation, boolean rejeu, String etag) { }
}
