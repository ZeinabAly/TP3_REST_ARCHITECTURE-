package hai704i.agence.api.vue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import hai704i.agence.api.vue.Vues.ReservationVue;
import hai704i.agence.service.Modele.Client;
import hai704i.agence.service.Modele.ReservationAgence;

/** Bonus E côté agence : les liens que voit le comparateur dépendent de l'état rendu par l'hôtel. */
class LiensHypermediaTest {

    private static ReservationAgence reservation(String statut) {
        return new ReservationAgence("soleil:R-1", "soleil:O-1", new Client("Ada", "ada@example.org"), 2, statut,
                Instant.EPOCH);
    }

    @Test
    void confirmeeOffreModifierEtAnnuler() {
        var liens = ReservationVue.depuis(reservation("CONFIRMEE"), "http://a").liens();
        assertEquals("DELETE", liens.get("annuler").methode());
        assertEquals("PUT", liens.get("modifier").methode());
        assertEquals("http://a/api/v1/reservations/soleil:R-1", liens.get("annuler").href());
    }

    @Test
    void annuleeNOffrePlusQueLaConsultation() {
        var liens = ReservationVue.depuis(reservation("ANNULEE"), "http://a").liens();
        assertFalse(liens.containsKey("annuler"));
        assertFalse(liens.containsKey("modifier"));
        assertTrue(liens.containsKey("self"));
    }
}
