package service;

import hai704i.agence.service.ErreurHotel;
import hai704i.agence.service.FautesAgence.*;
import hai704i.agence.service.Modele.*;
import hai704i.agence.service.PasserelleHotel;
import hai704i.agence.service.ServiceAgence;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;

/**
 Tests du métier de l'agence : de FAUX hôtels, aucun réseau. Chaque défaillance de l'étape A6 est
 jouée sans lancer un seul processus.
 */
class ServiceAgenceTest {

    private static final LocalDate D1 = LocalDate.of(2027, 1, 4);
    private static final Client ADA = new Client("Ada Lovelace", "ada@example.org");
    private static final Critere TOUT = new Critere("Montpellier", null, null, 1);

    /** Un hôtel scriptable : normal par défaut, défaillant si on lui donne une panne ou un refus. */
    static class FauxHotel implements PasserelleHotel {
        final List<OffreHotel> offres = new ArrayList<>();
        RuntimeException aLever;                 // levée par TOUTES les méthodes si non nulle
        long latenceMs;
        String derniereCle;
        String dernierEtag;
        boolean rejeu;
        int appelsReserver;

        FauxHotel(OffreHotel... offres) {
            this.offres.addAll(List.of(offres));
        }

        private void jouer() {
            if (latenceMs > 0) {
                try { Thread.sleep(latenceMs); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
            if (aLever != null) throw aLever;
        }

        @Override public List<OffreHotel> rechercher(Critere c) { jouer(); return offres; }

        @Override public OffreHotel offre(String id) {
            jouer();
            return offres.stream().filter(o -> o.id().equals(id)).findFirst()
                    .orElseThrow(() -> new ErreurHotel.Refus(404, "offre inconnue"));
        }

        @Override public Photo photo(String id) { jouer(); return new Photo(new byte[] {1, 2, 3}, "image/jpeg", "\"p\""); }

        @Override public EcritureHotel reserver(String id, Client c, int p, String cle) {
            jouer();
            appelsReserver++;
            derniereCle = cle;
            return new EcritureHotel(new ReservationHotel("R-1", id, c, p, "CONFIRMEE", Instant.EPOCH), rejeu, "\"1\"");
        }

        @Override public LectureHotel lire(String id) {
            jouer();
            return new LectureHotel(new ReservationHotel(id, "O-1001", ADA, 2, "CONFIRMEE", Instant.EPOCH), "\"1\"");
        }

        @Override public EcritureHotel modifier(String id, Client c, int p, String etag) {
            jouer();
            dernierEtag = etag;
            return new EcritureHotel(new ReservationHotel(id, "O-1001", c, p, "CONFIRMEE", Instant.EPOCH), false, "\"2\"");
        }

        @Override public void annuler(String id) { jouer(); }
    }

    private static OffreHotel offre(String id, String hotel, String prix) {
        return new OffreHotel(id, hotel, "Montpellier", 3, "101", 2, D1, D1.plusDays(3), 3, new BigDecimal(prix), true);
    }

    private static ServiceAgence agence(String marge, Map<String, PasserelleHotel> hotels) {
        return new ServiceAgence(hotels, new BigDecimal(marge), Runnable::run);
    }

    private static Map<String, PasserelleHotel> hotels(Object... paires) {
        Map<String, PasserelleHotel> m = new LinkedHashMap<>();
        for (int i = 0; i < paires.length; i += 2) m.put((String) paires[i], (PasserelleHotel) paires[i + 1]);
        return m;
    }

    // ---- marge et identifiants ------------------------------------------------------------------------

    @Test
    void laMargeSAppliqueEtLeMemePrixDeBaseDonneDeuxPrixSelonLAgence() {
        var soleil = new FauxHotel(offre("O-1001", "Hôtel du Soleil", "240.00"));
        var agence1 = agence("10", hotels("soleil", soleil));
        var agence2 = agence("25", hotels("soleil", soleil));

        assertEquals(new BigDecimal("264.00"), agence1.rechercher(TOUT).offres().get(0).prix());
        assertEquals(new BigDecimal("300.00"), agence2.rechercher(TOUT).offres().get(0).prix());
    }

    @Test
    void lArrondiEstAuCentime() {
        var h = new FauxHotel(offre("O-1", "H", "100.05"));
        assertEquals(new BigDecimal("112.06"), agence("12", hotels("a", h)).rechercher(TOUT).offres().get(0).prix());
        // 100.05 x 1,12 = 112,056 -> 112,06
    }

    @Test
    void deuxHotelsQuiEmploientLesMemesIdentifiantsResteExploitables() {
        var soleil = new FauxHotel(offre("O-1001", "Hôtel du Soleil", "240.00"));
        var mer = new FauxHotel(offre("O-1001", "Hôtel de la Mer", "210.00"));
        var agence = agence("0", hotels("soleil", soleil, "mer", mer));

        Recherche r = agence.rechercher(TOUT);

        assertEquals(2, r.offres().size());
        assertEquals("mer:O-1001", r.offres().get(0).id());       // classées par prix croissant
        assertEquals("soleil:O-1001", r.offres().get(1).id());
        assertEquals("Hôtel du Soleil", agence.offre("soleil:O-1001").hotelNom());   // et chacune retrouve SON hôtel
        assertEquals("Hôtel de la Mer", agence.offre("mer:O-1001").hotelNom());
    }

    @Test
    void unCodeDHotelNeContientPasLeSeparateur() {
        assertThrows(IllegalArgumentException.class, () -> agence("0", hotels("so:leil", new FauxHotel())));
    }

    @Test
    void desIdentifiantsMalFormesOuInconnusSontIntrouvables() {
        var agence = agence("0", hotels("soleil", new FauxHotel(offre("O-1001", "H", "100.00"))));
        assertThrows(OffreInconnue.class, () -> agence.offre("O-1001"));        // sans préfixe
        assertThrows(OffreInconnue.class, () -> agence.offre("inconnu:O-1001"));
        assertThrows(OffreInconnue.class, () -> agence.offre("soleil:"));
        assertThrows(OffreInconnue.class, () -> agence.offre(":O-1001"));
        assertThrows(OffreInconnue.class, () -> agence.offre("soleil:O-9999"));  // l'hôtel répond 404
        assertThrows(ReservationInconnue.class, () -> agence.lire("nimporte"));
    }

    // ---- défaillance partielle (A6) --------------------------------------------------------------------------

    @Test
    void unHotelArreteEtUnHotelLentNeFontPasEchouerLaRecherche() {
        var normal = new FauxHotel(offre("O-1", "Hôtel du Soleil", "240.00"));
        var lent = new FauxHotel();
        lent.aLever = new ErreurHotel.Panne(Nature.LENT, "délai de 2000 ms dépassé", null);
        var arrete = new FauxHotel();
        arrete.aLever = new ErreurHotel.Panne(Nature.INJOIGNABLE, "Connection refused", null);

        Recherche r = agence("0", hotels("soleil", normal, "lent", lent, "arrete", arrete)).rechercher(TOUT);

        assertEquals(1, r.offres().size(), "les offres de l'hôtel debout sont rendues");
        assertEquals(2, r.incidents().size());
        assertEquals("lent", r.incidents().get(0).hotel());
        assertEquals(Nature.LENT, r.incidents().get(0).nature());
        assertEquals("arrete", r.incidents().get(1).hotel());
        assertEquals(Nature.INJOIGNABLE, r.incidents().get(1).nature());
    }

    @Test
    void unHotelQuiRepond500EstUnIncidentDeCeFournisseurEtPasDeLAgence() {
        var normal = new FauxHotel(offre("O-1", "Hôtel du Soleil", "240.00"));
        var casse = new FauxHotel();
        casse.aLever = new ErreurHotel.Panne(Nature.ERREUR_HOTEL, "l'hôtel a répondu 500", null);

        Recherche r = agence("0", hotels("soleil", normal, "casse", casse)).rechercher(TOUT);

        assertEquals(1, r.offres().size());
        assertEquals(Nature.ERREUR_HOTEL, r.incidents().get(0).nature());   // distinct de LENT et de INJOIGNABLE
    }

    @Test
    void unDefautImprevuChezUnHotelNeFaitPasPerdreLesAutres() {
        var normal = new FauxHotel(offre("O-1", "Hôtel du Soleil", "240.00"));
        var bogue = new FauxHotel();
        bogue.aLever = new IllegalStateException("réponse illisible");

        Recherche r = agence("0", hotels("bogue", bogue, "soleil", normal)).rechercher(TOUT);

        assertEquals(1, r.offres().size());
        assertEquals(Nature.REPONSE_INATTENDUE, r.incidents().get(0).nature());
    }

    @Test
    void siPersonneNeRepondLErreurEstGlobaleEtDitQueC_EstEnAmont() {
        var a = new FauxHotel();
        a.aLever = new ErreurHotel.Panne(Nature.LENT, "lent", null);
        var b = new FauxHotel();
        b.aLever = new ErreurHotel.Panne(Nature.LENT, "lent", null);

        AmontIndisponible e = assertThrows(AmontIndisponible.class,
                () -> agence("0", hotels("a", a, "b", b)).rechercher(TOUT));

        assertEquals(2, e.incidents().size());
        assertTrue(e.delaiDepasse(), "tout le monde a été trop lent : 504");

        var c = new FauxHotel();
        c.aLever = new ErreurHotel.Panne(Nature.INJOIGNABLE, "refusé", null);
        AmontIndisponible mixte = assertThrows(AmontIndisponible.class,
                () -> agence("0", hotels("a", a, "c", c)).rechercher(TOUT));
        assertFalse(mixte.delaiDepasse(), "défaillances de natures différentes : 502");
    }

    @Test
    void unHotelSansOffreN_EstPasUnIncident() {
        Recherche r = agence("0", hotels("vide", new FauxHotel())).rechercher(TOUT);
        assertTrue(r.offres().isEmpty());
        assertTrue(r.incidents().isEmpty());
    }

    @Test
    void lesHotelsSontInterrogesEnParallele() {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            Map<String, PasserelleHotel> trois = new LinkedHashMap<>();
            for (String code : List.of("a", "b", "c")) {
                var h = new FauxHotel(offre("O-1", "Hôtel " + code, "100.00"));
                h.latenceMs = 400;
                trois.put(code, h);
            }
            var agence = new ServiceAgence(trois, BigDecimal.ZERO, pool);

            long debut = System.nanoTime();
            Recherche r = agence.rechercher(TOUT);
            long ms = (System.nanoTime() - debut) / 1_000_000;

            assertEquals(3, r.offres().size());
            assertTrue(ms < 1000, "séquentiel : ~1200 ms ; parallèle : ~400 ms (mesuré : " + ms + " ms)");
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void lesFiltresIncoherentsSontRefusesAvantTouteInterrogation() {
        var h = new FauxHotel(offre("O-1", "H", "100.00"));
        var agence = agence("0", hotels("a", h));
        assertThrows(RequeteInvalide.class, () -> agence.rechercher(new Critere(null, D1.plusDays(2), D1, 1)));
        assertThrows(RequeteInvalide.class, () -> agence.rechercher(new Critere(null, null, null, 0)));
    }

    // ---- écriture : clé d'idempotence, condition, refus -----------------------------------------------------------------

    @Test
    void laCleDIdempotenceEstTransmiseTelleQuelleALHotel() {
        var h = new FauxHotel(offre("O-1001", "H", "100.00"));
        var agence = agence("0", hotels("soleil", h));

        var ecriture = agence.reserver("soleil:O-1001", ADA, 2, "cle-du-comparateur-42");

        assertEquals("cle-du-comparateur-42", h.derniereCle);
        assertEquals("O-1001", ecriture.reservation().offreId().substring("soleil:".length()));
        assertEquals("soleil:R-1", ecriture.reservation().id());
        assertFalse(ecriture.rejeu());
    }

    @Test
    void leRejeuSignaleParLHotelRemonteJusqueAuComparateur() {
        var h = new FauxHotel(offre("O-1001", "H", "100.00"));
        h.rejeu = true;
        assertTrue(agence("0", hotels("soleil", h)).reserver("soleil:O-1001", ADA, 2, "k").rejeu());
    }

    @Test
    void laConditionIfMatchEstRelayeTelleQuelle() {
        var h = new FauxHotel();
        var agence = agence("0", hotels("soleil", h));
        var ecriture = agence.modifier("soleil:R-7", ADA, 3, "\"5\"");
        assertEquals("\"5\"", h.dernierEtag);
        assertEquals("\"2\"", ecriture.etag());
    }

    @Test
    void lesRefusMetierDeLHotelSontRelaisAvecLeurStatut() {
        for (int statut : new int[] {409, 412, 422, 428}) {
            var h = new FauxHotel();
            h.aLever = new ErreurHotel.Refus(statut, "refus " + statut);
            RefusMetier e = assertThrows(RefusMetier.class,
                    () -> agence("0", hotels("soleil", h)).reserver("soleil:O-1", ADA, 2, null));
            assertEquals(statut, e.statut());
            assertEquals("soleil", e.hotel());
        }
    }

    @Test
    void unRefusDAuthentificationDeLHotelEstUnProblemeEnAmontPasUneFauteDuClient() {
        var h = new FauxHotel();
        h.aLever = new ErreurHotel.Refus(401, "secret incorrect");
        AmontIndisponible e = assertThrows(AmontIndisponible.class,
                () -> agence("0", hotels("soleil", h)).reserver("soleil:O-1", ADA, 2, null));
        assertEquals(Nature.REPONSE_INATTENDUE, e.incidents().get(0).nature());
    }

    @Test
    void uneReservationDUneAutreAgenceEstIntrouvablePourNous() {
        var h = new FauxHotel();
        h.aLever = new ErreurHotel.Refus(403, "pas à vous");
        assertThrows(ReservationInconnue.class, () -> agence("0", hotels("soleil", h)).lire("soleil:R-1"));
    }

    @Test
    void unHotelTombePendantUneEcritureEstUnProblemeEnAmontNommeParSonHotel() {
        var h = new FauxHotel();
        h.aLever = new ErreurHotel.Panne(Nature.LENT, "délai dépassé", null);
        AmontIndisponible e = assertThrows(AmontIndisponible.class,
                () -> agence("0", hotels("soleil", h)).reserver("soleil:O-1", ADA, 2, "k"));
        assertEquals("soleil", e.incidents().get(0).hotel());
        assertTrue(e.delaiDepasse());
    }
}
