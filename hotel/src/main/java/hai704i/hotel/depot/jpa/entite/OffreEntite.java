package hai704i.hotel.depot.jpa.entite;

import hai704i.hotel.domaine.Offre;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Ce que la base stocke pour une offre.
 *
 * <p>Ni la représentation HTTP, ni le type du métier : elle porte les contraintes du
 * stockage (constructeur sans argument, champs mutables, longueurs de colonnes).
 * Elle n'apparaît JAMAIS dans un contrôleur ni dans une réponse.
 */
@Entity
@Table(name = "OFFRE")
public class OffreEntite {

    @Id
    @Column(name = "ID", length = 20)
    private String id;

    @Column(name = "NUMERO_CHAMBRE", nullable = false, length = 10)
    private String numeroChambre;

    @Column(name = "CAPACITE", nullable = false)
    private int capacite;

    @Column(name = "DEBUT", nullable = false)
    private LocalDate debut;

    @Column(name = "FIN", nullable = false)
    private LocalDate fin;

    @Column(name = "PRIX_TOTAL", nullable = false, precision = 10, scale = 2)
    private BigDecimal prixTotal;

    @Column(name = "DISPONIBLE", nullable = false)
    private boolean disponible;

    @Column(name = "VERSION_OFFRE", nullable = false)
    private int version;

    protected OffreEntite() {
        // exigé par JPA
    }

    // Récupérer une entité Offre immuable pour la transformer en objet stockable en bd
    public static OffreEntite depuis(Offre o) {
        OffreEntite e = new OffreEntite();
        e.id = o.id();
        e.majDepuis(o);
        return e;
    }

    public void majDepuis(Offre o) {
        this.numeroChambre = o.numeroChambre();
        this.capacite = o.capacite();
        this.debut = o.debut();
        this.fin = o.fin();
        this.prixTotal = o.prixTotal();
        this.disponible = o.disponible();
        this.version = o.version();
    }

    // De OffreEntite (BD) vers Offre
    public Offre vers() {
        return new Offre(id, numeroChambre, capacite, debut, fin, prixTotal, disponible, version);
    }
}
