package hai704i.hotel.depot.mysql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import hai704i.hotel.domaine.Client;
import hai704i.hotel.domaine.Offre;
import hai704i.hotel.domaine.Reservation;
import hai704i.hotel.domaine.StatutReservation;

/**
 * Teste le SQL de la réalisation MySQL SANS serveur MySQL : H2 en mode de compatibilité MySQL, avec le MÊME
 * fichier schema.sql que la production. Ce n'est pas une preuve de compatibilité MySQL à 100 % (la preuve, c'est
 * la démonstration sur le vrai serveur), mais cela vérifie le contrat du dépôt : mêmes résultats que la mémoire et JPA.
 */
class DepotsMysqlTest {

    private OffreDepotMysql offres;
    private ReservationDepotMysql reservations;

    @BeforeEach
    void base() {
        var source = new DriverManagerDataSource(
                "jdbc:h2:mem:mysql" + System.nanoTime() + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
        new ResourceDatabasePopulator(new ClassPathResource("mysql/schema.sql")).execute(source);
        JdbcClient jdbc = JdbcClient.create(source);
        offres = new OffreDepotMysql(jdbc);
        reservations = new ReservationDepotMysql(jdbc, offres);
    }

    private static Offre offre(String id, String chambre, int capacite, String debut, boolean libre) {
        LocalDate d = LocalDate.parse(debut);
        return new Offre(id, chambre, capacite, d, d.plusDays(3), new BigDecimal("240.00"), libre, 1);
    }

    private static Reservation reservation(String id, String offreId, String cle) {
        return new Reservation(id, offreId, "AG-01", new Client("Ada", "ada@example.org"), 2,
                StatutReservation.CONFIRMEE, Instant.parse("2027-01-01T10:15:30.123456Z"), 1, cle, "empreinte");
    }

    @Test
    void uneOffreEnregistreeEstRelueIdentique() {
        Offre o = offre("O-1", "101", 2, "2027-01-04", true);
        offres.enregistrer(o);

        assertEquals(o, offres.parId("O-1").orElseThrow());
        assertEquals(1, offres.compter());
        assertTrue(offres.parId("O-9").isEmpty());
    }

    @Test
    void enregistrerDeuxFoisMetAJourSansDoublon() {
        Offre o = offre("O-1", "101", 2, "2027-01-04", true);
        offres.enregistrer(o);
        offres.enregistrer(o.prise());

        assertEquals(1, offres.compter());
        assertFalse(offres.parId("O-1").orElseThrow().disponible());
        assertEquals(2, offres.parId("O-1").orElseThrow().version());
    }

    @Test
    void chercherFiltreParPeriodeCapaciteEtDisponibilitePuisTrie() {
        offres.enregistrer(offre("O-2", "102", 2, "2027-01-07", true));
        offres.enregistrer(offre("O-1", "101", 2, "2027-01-04", true));
        offres.enregistrer(offre("O-3", "201", 4, "2027-01-04", true));
        offres.enregistrer(offre("O-4", "103", 2, "2027-01-04", false));

        var du = LocalDate.parse("2027-01-01");
        var au = LocalDate.parse("2027-02-01");

        assertEquals(java.util.List.of("O-1", "O-3", "O-2"),
                offres.chercher(du, au, 1, true).stream().map(Offre::id).toList());
        assertEquals(java.util.List.of("O-3"),
                offres.chercher(du, au, 3, true).stream().map(Offre::id).toList(), "capacité insuffisante exclue");
        assertEquals(4, offres.chercher(du, au, 1, false).size(), "les non disponibles reviennent si on le demande");
        assertEquals(1, offres.chercher(du, LocalDate.parse("2027-01-08"), 1, true).stream()
                .filter(x -> x.id().equals("O-1")).count(), "la période doit tenir dans [du, au]");
    }

    @Test
    void uneReservationSurvitAuRoundTripEtSeRetrouveParSaCle() {
        Offre o = offre("O-1", "101", 2, "2027-01-04", true);
        offres.enregistrer(o);
        Reservation r = reservation("R-1", "O-1", "cle-1");

        reservations.enregistrerAvecOffre(r, o.prise());

        assertEquals(r, reservations.parId("R-1").orElseThrow());
        assertEquals(r, reservations.parCle("AG-01", "cle-1").orElseThrow());
        assertTrue(reservations.parCle("AG-02", "cle-1").isEmpty(), "la clé est propre à chaque agence");
        assertFalse(offres.parId("O-1").orElseThrow().disponible());
        assertEquals(1, reservations.compter());
    }

    @Test
    void modifierEtAnnulerMettentAJourSeulementCeQuiPeutChanger() {
        Offre o = offre("O-1", "101", 2, "2027-01-04", true);
        offres.enregistrer(o);
        Reservation r = reservation("R-1", "O-1", null);
        reservations.enregistrerAvecOffre(r, o.prise());

        reservations.enregistrerAvecOffre(r.annulee(), o.prise().liberee());

        Reservation relue = reservations.parId("R-1").orElseThrow();
        assertEquals(StatutReservation.ANNULEE, relue.statut());
        assertEquals(r.creeLe(), relue.creeLe());
        assertTrue(offres.parId("O-1").orElseThrow().disponible());
        assertEquals(1, reservations.compter(), "annuler ne supprime pas : suppression logique");
    }

    @Test
    void plusieursReservationsSansCleCohabitent() {
        Offre a = offre("O-1", "101", 2, "2027-01-04", true);
        Offre b = offre("O-2", "102", 2, "2027-01-04", true);
        offres.enregistrer(a);
        offres.enregistrer(b);

        reservations.enregistrerAvecOffre(reservation("R-1", "O-1", null), a.prise());
        reservations.enregistrerAvecOffre(reservation("R-2", "O-2", null), b.prise());

        assertEquals(2, reservations.compter(), "l'index unique accepte plusieurs NULL (comme MySQL)");
    }
}
