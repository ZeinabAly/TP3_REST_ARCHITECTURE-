package hai704i.comparateur.service;

import hai704i.comparateur.service.Modele.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Une agence scriptable pour les tests : normale par défaut, défaillante si on lui donne une faute.
 * Partagée par les tests du métier et ceux de la CLI : ni l'un ni l'autre ne lancent de réseau.
 */
public class FausseAgence implements PasserelleAgence {

    public final List<OffreAgence> offres = new ArrayList<>();
    public final List<String> incidentsHotels = new ArrayList<>();
    /** Levée par TOUTES les méthodes tant qu'elle n'est pas nulle. */
    public RuntimeException faute;
    /** Levée UNE SEULE FOIS par reserver (réponse perdue), puis la réservation aboutit. */
    public RuntimeException fauteUneFoisSurReserver;
    /** Levée seulement par offre() : l'agence tombe APRÈS la recherche. */
    public RuntimeException fauteSurOffre;
    public long latenceMs;
    public boolean rejeu;
    public String etag = "\"1\"";

    public final List<String> clesRecues = new ArrayList<>();
    public int appelsReserver;
    public String dernierEtagRecu;
    public String statut = "CONFIRMEE";

    public FausseAgence avec(OffreAgence... o) {
        offres.addAll(List.of(o));
        return this;
    }

    public static OffreAgence offre(String id, String hotel, String chambre, String prix) {
        LocalDate d = LocalDate.of(2027, 1, 4);
        return new OffreAgence(id, hotel, "Montpellier", 3, chambre, 2, d, d.plusDays(3), 3, new BigDecimal(prix), true);
    }

    private void jouer() {
        if (latenceMs > 0) {
            try {
                Thread.sleep(latenceMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (faute != null) {
            throw faute;
        }
    }

    @Override
    public RechercheAgence rechercher(Critere c) {
        jouer();
        return new RechercheAgence(List.copyOf(offres), List.copyOf(incidentsHotels));
    }

    @Override
    public OffreAgence offre(String idOffre) {
        jouer();
        if (fauteSurOffre != null) {
            throw fauteSurOffre;
        }
        return offres.stream().filter(o -> o.id().equals(idOffre)).findFirst()
                .orElseThrow(() -> new ErreurAgence.Refus(ErreurAgence.Raison.INTROUVABLE, "offre inconnue : " + idOffre));
    }

    @Override
    public Photo photo(String idOffre) {
        jouer();
        return new Photo(new byte[] {1}, "image/jpeg", "\"p\"");
    }

    @Override
    public EcritureAgence reserver(String idOffre, Client c, int personnes, String cle) {
        jouer();
        appelsReserver++;
        clesRecues.add(cle);
        if (fauteUneFoisSurReserver != null) {
            RuntimeException f = fauteUneFoisSurReserver;
            fauteUneFoisSurReserver = null;
            throw f;
        }
        return new EcritureAgence(new ReservationAgence("soleil:R-" + appelsReserver, idOffre, c, personnes,
                "CONFIRMEE", Instant.EPOCH), rejeu, etag);
    }

    @Override
    public LectureAgence lire(String idReservation) {
        jouer();
        return new LectureAgence(new ReservationAgence(idReservation, "soleil:O-1", new Client("Ada", "ada@example.org"),
                2, statut, Instant.EPOCH), etag);
    }

    @Override
    public EcritureAgence modifier(String idReservation, Client c, int personnes, String etagRecu) {
        jouer();
        dernierEtagRecu = etagRecu;
        return new EcritureAgence(new ReservationAgence(idReservation, "soleil:O-1", c, personnes, "CONFIRMEE",
                Instant.EPOCH), false, "\"2\"");
    }

    @Override
    public void annuler(String idReservation) {
        jouer();
    }
}
