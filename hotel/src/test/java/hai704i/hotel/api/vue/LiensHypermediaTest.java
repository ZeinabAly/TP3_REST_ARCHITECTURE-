package hai704i.hotel.api.vue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import hai704i.hotel.domaine.Client;
import hai704i.hotel.domaine.InfoHotel;
import hai704i.hotel.domaine.Offre;
import hai704i.hotel.domaine.Reservation;
import hai704i.hotel.domaine.StatutReservation;

/** Bonus E : les liens publiés VARIENT avec l'état de la ressource. */
class LiensHypermediaTest {

    private static final String BASE = "http://h";

    private static Reservation reservation(StatutReservation statut) {
        return new Reservation("R-1", "O-1", "AG-01", new Client("Ada", "ada@example.org"), 2, statut,
                Instant.EPOCH, 1, "k", "e");
    }

    @Test
    void uneReservationConfirmeeOffreModifierEtAnnuler() {
        var liens = ReservationVue.depuis(reservation(StatutReservation.CONFIRMEE), BASE).liens();

        assertEquals("DELETE", liens.get("annuler").methode());
        assertEquals("PUT", liens.get("modifier").methode());
        assertEquals("http://h/api/v1/reservations/R-1", liens.get("annuler").href());
        assertEquals(null, liens.get("self").methode(), "un simple GET ne porte pas de méthode");
    }

    @Test
    void uneReservationAnnuleeNOffrePlusQueLaConsultation() {
        var liens = ReservationVue.depuis(reservation(StatutReservation.ANNULEE), BASE).liens();

        assertFalse(liens.containsKey("annuler"));
        assertFalse(liens.containsKey("modifier"));
        assertTrue(liens.containsKey("self") && liens.containsKey("offre"));
    }

    @Test
    void uneOffreNePropose_reserver_QueTantQuElleEstLibre() {
        var hotel = new InfoHotel("soleil", "Hôtel du Soleil", "Montpellier", 4);
        Offre libre = new Offre("O-1", "101", 2, LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 7),
                new BigDecimal("240.00"), true, 1);

        assertEquals("POST", OffreVue.depuis(libre, hotel, BASE).liens().get("reserver").methode());
        assertFalse(OffreVue.depuis(libre.prise(), hotel, BASE).liens().containsKey("reserver"));
    }
}
