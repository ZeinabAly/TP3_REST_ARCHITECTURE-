package hai704i.hotel.depot.jpa.entite;

import hai704i.hotel.domaine.Client;
import hai704i.hotel.domaine.Reservation;
import hai704i.hotel.domaine.StatutReservation;
import jakarta.persistence.*;

import java.time.Instant;

/**
 * Ce que la base stocke pour une réservation.
 *
 * <p>La contrainte d'unicité (agence, clé d'idempotence) est un filet de sécurité :
 * même si deux requêtes rejouées arrivaient en même temps, la base refuserait le doublon.
 */
@Entity
@Table(name = "RESERVATION",
        uniqueConstraints = @UniqueConstraint(columnNames = {"AGENCE_ID", "CLE_IDEMPOTENCE"}))
public class ReservationEntite {

    @Id
    @Column(name = "ID", length = 20)
    private String id;

    @Column(name = "OFFRE_ID", nullable = false, length = 20)
    private String offreId;

    @Column(name = "AGENCE_ID", nullable = false, length = 40)
    private String agenceId;

    @Column(name = "CLIENT_NOM", nullable = false, length = 80)
    private String clientNom;

    @Column(name = "CLIENT_COURRIEL", nullable = false, length = 120)
    private String clientCourriel;

    @Column(name = "PERSONNES", nullable = false)
    private int personnes;

    @Enumerated(EnumType.STRING)
    @Column(name = "STATUT", nullable = false, length = 12)
    private StatutReservation statut;

    @Column(name = "CREE_LE", nullable = false)
    private Instant creeLe;

    @Column(name = "VERSION_RES", nullable = false)
    private int version;

    @Column(name = "CLE_IDEMPOTENCE", length = 100)
    private String cleIdempotence;

    @Column(name = "EMPREINTE", nullable = false, length = 64)
    private String empreinte;

    protected ReservationEntite() {
        // exigé par JPA
    }

    public static ReservationEntite depuis(Reservation r) {
        ReservationEntite e = new ReservationEntite();
        e.id = r.id();
        e.offreId = r.offreId();
        e.agenceId = r.agenceId();
        e.creeLe = r.creeLe();
        e.cleIdempotence = r.cleIdempotence();
        e.empreinte = r.empreinte();
        e.majDepuis(r);
        return e;
    }

    /** Seuls les champs qui peuvent changer après la création. */
    public void majDepuis(Reservation r) {
        this.clientNom = r.client().nom();
        this.clientCourriel = r.client().courriel();
        this.personnes = r.personnes();
        this.statut = r.statut();
        this.version = r.version();
    }

    public Reservation vers() {
        return new Reservation(id, offreId, agenceId, new Client(clientNom, clientCourriel),
                personnes, statut, creeLe, version, cleIdempotence, empreinte);
    }
}
