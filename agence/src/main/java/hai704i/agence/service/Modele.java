package hai704i.agence.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 Le vocabulaire MÉTIER de l'agence. Aucune annotation, aucun type HTTP : ces types ne sont
 ni ceux de l'hôtel (qu'elle ne connaît que par son API), ni ceux de sa propre API (paquetage
  (api.vue). Trois modèles, trois rôles.
 */
public final class Modele {

    private Modele() { }

    /** Ce que cherche le voyageur. */
    public record Critere(String ville, LocalDate du, LocalDate au, int personnes) { }

    /** Le voyageur. */
    public record Client(String nom, String courriel) { }

    /** Une offre telle que l'HÔTEL la publie : le prix est son prix de base. Ne sort jamais de l'agence. */
    public record OffreHotel(String id, String hotelNom, String ville, int etoiles, String chambre, int capacite,
                             LocalDate debut, LocalDate fin, long nuits, BigDecimal prix, boolean disponible) { }

    /** Une offre telle que l'AGENCE la publie : identifiant unique entre hôtels, prix marge incluse. */
    public record OffreAgence(String id, String hotelNom, String ville, int etoiles, String chambre, int capacite,
                              LocalDate debut, LocalDate fin, long nuits, BigDecimal prix, boolean disponible) { }

    /** Une réservation telle que l'hôtel la rend. */
    public record ReservationHotel(String id, String offreId, Client client, int personnes, String statut,
                                   Instant creeLe) { }

    /** Une réservation telle que l'agence la publie (identifiants rendus uniques). */
    public record ReservationAgence(String id, String offreId, Client client, int personnes, String statut,
                                    Instant creeLe) { }

    /** Résultat d'une lecture d'hôtel : la réservation et son ETag. */
    public record LectureHotel(ReservationHotel reservation, String etag) { }

    /** Résultat d'une écriture chez l'hôtel : rejeu vaut vrai si l'hôtel a répondu 200 (rien créé). */
    public record EcritureHotel(ReservationHotel reservation, boolean rejeu, String etag) { }

    public record Lecture(ReservationAgence reservation, String etag) { }

    public record Ecriture(ReservationAgence reservation, boolean rejeu, String etag) { }

    public record Photo(byte[] octets, String type, String etag) { }

    /** Ce qui a mal tourné chez UN hôtel, dit dans le vocabulaire de l'agence */
    public enum Nature {
        /** Rien n'écoute (port fermé, machine éteinte, nom inconnu) : une panne, pas une décision */
        INJOIGNABLE,
        /** L'hôtel écoute mais n'a pas répondu dans le délai : il est peut-être vivant, on ne sait pas */
        LENT,
        /** L'hôtel a répondu, mais par une erreur serveur (5xx) : le défaut est chez lui */
        ERREUR_HOTEL,
        /** L'hôtel a répondu quelque chose que l'agence ne sait pas interpréter (réponse illisible, 4xx inattendu) */
        REPONSE_INATTENDUE
    }

    public record Incident(String hotel, Nature nature, String detail) { }

    /** Le résultat d'une recherche : ce qu'on a obtenu ET ce qui a échoué */
    public record Recherche(List<OffreAgence> offres, List<Incident> incidents) { }
}
