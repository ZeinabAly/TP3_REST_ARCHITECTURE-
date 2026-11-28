package hai704i.comparateur.service;

import hai704i.comparateur.service.ErreurAgence.AucuneAgence;
import hai704i.comparateur.service.ErreurAgence.Panne;
import hai704i.comparateur.service.ErreurAgence.Raison;
import hai704i.comparateur.service.ErreurAgence.Refus;
import hai704i.comparateur.service.Modele.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static hai704i.comparateur.service.FausseAgence.offre;
import static org.junit.jupiter.api.Assertions.*;

/** Tests du métier du comparateur : de FAUSSES agences, aucun réseau, aucun affichage. */
class ComparateurTest {

    private static final Critere TOUT = new Critere(null, null, null, 1);
    private static final Client ADA = new Client("Ada Lovelace", "ada@example.org");

    private static Comparateur comparateur(Object... paires) {
        Map<String, PasserelleAgence> m = new LinkedHashMap<>();
        for (int i = 0; i < paires.length; i += 2) {
            m.put((String) paires[i], (PasserelleAgence) paires[i + 1]);
        }
        return new Comparateur(m, Runnable::run);
    }

    // ---- regrouper et classer ---------------------------------------------------------------------------------

    @Test
    void laMemeChambreChezDeuxAgencesFormeUnGroupeAvecDeuxPrix() {
        var ag1 = new FausseAgence().avec(offre("soleil:O-1001", "Hôtel du Soleil", "101", "264.00"));
        var ag2 = new FausseAgence().avec(offre("soleil:O-1001", "Hôtel du Soleil", "101", "300.00"));

        Comparaison c = comparateur("AG-01", ag1, "AG-02", ag2).comparer(TOUT);

        assertEquals(1, c.offres().size(), "l'identifiant d'offre est le même, mais la clé de groupe est la chambre");
        var groupe = c.offres().get(0);
        assertEquals(2, groupe.propositions().size());
        assertEquals("AG-01", groupe.meilleure().agence());
        assertEquals(new BigDecimal("264.00"), groupe.meilleure().prix());
        assertEquals("AG-02", groupe.propositions().get(1).agence());
        assertTrue(c.incidents().isEmpty());
    }

    @Test
    void laMeilleureAgenceEstCelleDuPrixLePlusBasMemeSiElleEstDeclareeEnSecond() {
        var chere = new FausseAgence().avec(offre("a:O-1", "H", "1", "300.00"));
        var pasChere = new FausseAgence().avec(offre("a:O-1", "H", "1", "200.00"));
        assertEquals("AG-02", comparateur("AG-01", chere, "AG-02", pasChere).comparer(TOUT).offres().get(0)
                .meilleure().agence());
    }

    @Test
    void desChambresOuDesPeriodesDifferentesNeSontPasFusionnees() {
        var ag = new FausseAgence().avec(
                offre("x:1", "Hôtel du Soleil", "101", "264.00"),
                offre("x:2", "Hôtel du Soleil", "102", "300.00"),
                offre("y:1", "Hôtel de la Mer", "101", "231.00"));   // même numéro de chambre, autre hôtel

        assertEquals(3, comparateur("AG-01", ag).comparer(TOUT).offres().size());
    }

    @Test
    void lesGroupesSontClassesParMeilleurPrix() {
        var ag = new FausseAgence().avec(
                offre("x:1", "Hôtel du Soleil", "101", "264.00"),
                offre("y:1", "Hôtel de la Mer", "11", "231.00"),
                offre("z:1", "Hôtel Lent", "1", "198.00"));

        List<BigDecimal> prix = comparateur("AG-01", ag).comparer(TOUT).offres().stream()
                .map(o -> o.meilleure().prix()).toList();

        assertEquals(List.of(new BigDecimal("198.00"), new BigDecimal("231.00"), new BigDecimal("264.00")), prix);
    }

    // ---- défaillances (A8 : survivre à une agence absente) ---------------------------------------------------------------

    @Test
    void uneAgenceAbsenteNeFaitPasEchouerLaComparaison() {
        var vivante = new FausseAgence().avec(offre("soleil:O-1", "H", "101", "264.00"));
        var absente = new FausseAgence();
        absente.faute = new Panne(Nature.INJOIGNABLE, "Connection refused", null);

        Comparaison c = comparateur("AG-01", vivante, "AG-ABSENTE", absente).comparer(TOUT);

        assertEquals(1, c.offres().size());
        assertEquals(1, c.incidents().size());
        assertEquals("AG-ABSENTE", c.incidents().get(0).agence());
        assertEquals(Nature.INJOIGNABLE, c.incidents().get(0).nature());
    }

    @Test
    void uneAgenceLenteEtUneAgenceEnErreurSontDeuxIncidentsDifferents() {
        var vivante = new FausseAgence().avec(offre("s:1", "H", "1", "100.00"));
        var lente = new FausseAgence();
        lente.faute = new Panne(Nature.LENT, "délai dépassé", null);
        var cassee = new FausseAgence();
        cassee.faute = new Panne(Nature.ERREUR_AGENCE, "500", null);

        Comparaison c = comparateur("A", vivante, "B", lente, "C", cassee).comparer(TOUT);

        assertEquals(Nature.LENT, c.incidents().get(0).nature());
        assertEquals(Nature.ERREUR_AGENCE, c.incidents().get(1).nature());
    }

    @Test
    void uneAgenceDontLesHotelsSontTombesDonneUnResultatPartielSansPerdreSesOffres() {
        var ag = new FausseAgence().avec(offre("soleil:O-1", "H", "101", "264.00"));
        ag.incidentsHotels.add("hôtel « lent » : LENT (délai d'attente dépassé)");

        Comparaison c = comparateur("AG-01", ag).comparer(TOUT);

        assertEquals(1, c.offres().size(), "les offres de l'hôtel debout sont conservées");
        assertEquals(Nature.RESULTAT_PARTIEL, c.incidents().get(0).nature());
        assertTrue(c.incidents().get(0).detail().contains("lent"));
    }

    @Test
    void siAucuneAgenceNeRepondLErreurEstGlobaleEtNommeChaqueIncident() {
        var a = new FausseAgence();
        a.faute = new Panne(Nature.INJOIGNABLE, "refusé", null);
        var b = new FausseAgence();
        b.faute = new Panne(Nature.AMONT_INDISPONIBLE, "ses hôtels ne répondent pas", null);

        AucuneAgence e = assertThrows(AucuneAgence.class, () -> comparateur("A", a, "B", b).comparer(TOUT));

        assertEquals(2, e.incidents().size());
        assertEquals(Nature.AMONT_INDISPONIBLE, e.incidents().get(1).nature());
    }

    @Test
    void uneAgenceSansOffreN_EstPasUnIncident() {
        Comparaison c = comparateur("AG-01", new FausseAgence()).comparer(TOUT);
        assertTrue(c.offres().isEmpty());
        assertTrue(c.incidents().isEmpty());
    }

    @Test
    void unDefautImprevuChezUneAgenceNeFaitPasPerdreLesAutres() {
        var ok = new FausseAgence().avec(offre("s:1", "H", "1", "100.00"));
        var bogue = new FausseAgence();
        bogue.faute = new IllegalStateException("réponse illisible");

        Comparaison c = comparateur("A", bogue, "B", ok).comparer(TOUT);

        assertEquals(1, c.offres().size());
        assertEquals(Nature.REPONSE_INATTENDUE, c.incidents().get(0).nature());
    }

    @Test
    void lesAgencesSontInterrogeesEnParallele() {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            Map<String, PasserelleAgence> m = new LinkedHashMap<>();
            for (String code : List.of("A", "B", "C")) {
                var ag = new FausseAgence().avec(offre(code + ":1", "H" + code, "1", "100.00"));
                ag.latenceMs = 400;
                m.put(code, ag);
            }
            long debut = System.nanoTime();
            Comparaison c = new Comparateur(m, pool).comparer(TOUT);
            long ms = (System.nanoTime() - debut) / 1_000_000;

            assertEquals(3, c.offres().size());
            assertTrue(ms < 1000, "séquentiel : ~1200 ms ; parallèle : ~400 ms (mesuré : " + ms + " ms)");
        } finally {
            pool.shutdown();
        }
    }

    // ---- réserver, retrouver ---------------------------------------------------------------------------------------------------

    @Test
    void laReferenceDitQuelleAgenceAPrisLaReservationEtLaCleArriveeTelleQuelle() {
        var ag1 = new FausseAgence();
        var ag2 = new FausseAgence();

        Ecriture e = comparateur("AG-01", ag1, "AG-02", ag2)
                .reserver(new Proposition("AG-02", "soleil:O-1001", new BigDecimal("300.00")), ADA, 2, "cle-42");

        assertEquals("AG-02/soleil:R-1", e.reservation().reference());
        assertEquals(0, ag1.appelsReserver, "seule l'agence choisie est appelée");
        assertEquals(List.of("cle-42"), ag2.clesRecues);
        assertFalse(e.rejeu());
    }

    @Test
    void retrouverEtModifierSAdressentALaBonneAgence() {
        var ag2 = new FausseAgence();
        var c = comparateur("AG-01", new FausseAgence(), "AG-02", ag2);

        var lecture = c.retrouver("AG-02/soleil:R-7");
        assertEquals("AG-02/soleil:R-7", lecture.reservation().reference());
        assertEquals("\"1\"", lecture.etag());

        c.modifier("AG-02/soleil:R-7", ADA, 3, lecture.etag());
        assertEquals("\"1\"", ag2.dernierEtagRecu, "la condition lue est celle qui est renvoyée");
    }

    @Test
    void consulterRelitLOffreAupresDeLAgenceDeLaProposition() {
        var ag1 = new FausseAgence().avec(offre("soleil:O-1001", "Hôtel du Soleil", "101", "264.00"));
        var ag2 = new FausseAgence().avec(offre("soleil:O-1001", "Hôtel du Soleil", "101", "300.00"));
        var c = comparateur("AG-01", ag1, "AG-02", ag2);

        var vue = c.consulter(new Proposition("AG-02", "soleil:O-1001", new BigDecimal("300.00")));

        assertEquals(new BigDecimal("300.00"), vue.prix(), "le prix relu est celui de l'agence interrogée");
        assertTrue(vue.disponible());
        assertThrows(Refus.class, () -> c.consulter(new Proposition("AG-01", "soleil:O-9999", BigDecimal.ONE)));
    }

    @Test
    void uneReferenceMalFormeeOuUneAgenceInconnueSontIntrouvables() {
        var c = comparateur("AG-01", new FausseAgence());
        for (String mauvaise : new String[] {"soleil:R-1", "/soleil:R-1", "AG-01/", "AG-09/soleil:R-1", null}) {
            Refus r = assertThrows(Refus.class, () -> c.retrouver(mauvaise));
            assertEquals(Raison.INTROUVABLE, r.raison());
        }
    }

    @Test
    void unCodeDAgenceNeContientPasLeSeparateur() {
        assertThrows(IllegalArgumentException.class, () -> comparateur("AG/01", new FausseAgence()));
    }
}
