package hai704i.hotel.service;

import hai704i.hotel.depot.OffreDepot;
import hai704i.hotel.depot.ReservationDepot;
import hai704i.hotel.domaine.*;
import hai704i.hotel.service.Fautes.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests du MÉTIER, sans Spring, sans réseau, sans base : les dépôts sont des faux écrits ici.
 * Si ces tests réclamaient un serveur, la frontière entre HTTP et métier serait mal placée.
 */
class ServiceReservationsTest {

    // ---- faux dépôts -------------------------------------------------------------------------

    static class FauxOffres implements OffreDepot {
        final Map<String, Offre> contenu = new HashMap<>();

        @Override
        public List<Offre> chercher(LocalDate du, LocalDate au, int personnes, boolean disponiblesSeulement) {
            return contenu.values().stream()
                    .filter(o -> !o.debut().isBefore(du) && !o.fin().isAfter(au))
                    .filter(o -> o.capacite() >= personnes)
                    .filter(o -> !disponiblesSeulement || o.disponible())
                    .sorted(Comparator.comparing(Offre::debut).thenComparing(Offre::numeroChambre))
                    .toList();
        }

        @Override
        public Optional<Offre> parId(String id) {
            return Optional.ofNullable(contenu.get(id));
        }

        @Override
        public Offre enregistrer(Offre offre) {
            contenu.put(offre.id(), offre);
            return offre;
        }

        @Override
        public long compter() {
            return contenu.size();
        }
    }

    static class FaussesReservations implements ReservationDepot {
        final Map<String, Reservation> contenu = new HashMap<>();
        final FauxOffres offres;

        FaussesReservations(FauxOffres offres) {
            this.offres = offres;
        }

        @Override
        public Optional<Reservation> parId(String id) {
            return Optional.ofNullable(contenu.get(id));
        }

        @Override
        public Optional<Reservation> parCle(String agenceId, String cle) {
            return contenu.values().stream()
                    .filter(r -> r.agenceId().equals(agenceId) && cle.equals(r.cleIdempotence()))
                    .findFirst();
        }

        @Override
        public Reservation enregistrer(Reservation reservation) {
            contenu.put(reservation.id(), reservation);
            return reservation;
        }

        @Override
        public Reservation enregistrerAvecOffre(Reservation reservation, Offre offre) {
            offres.enregistrer(offre);
            return enregistrer(reservation);
        }

        @Override
        public long compter() {
            return contenu.size();
        }
    }

    // ---- mise en place -------------------------------------------------------------------------

    private static final LocalDate D1 = LocalDate.of(2027, 1, 4);
    private static final Client ADA = new Client("Ada Lovelace", "ada@example.org");

    private FauxOffres offres;
    private FaussesReservations reservations;
    private ServiceReservations service;
    private ServiceOffres serviceOffres;

    @BeforeEach
    void preparer() {
        offres = new FauxOffres();
        reservations = new FaussesReservations(offres);
        offres.enregistrer(new Offre("O-1", "101", 2, D1, D1.plusDays(3), new BigDecimal("240.00"), true, 1));
        offres.enregistrer(new Offre("O-2", "201", 4, D1, D1.plusDays(3), new BigDecimal("420.00"), true, 1));
        offres.enregistrer(new Offre("O-3", "101", 2, D1.plusDays(3), D1.plusDays(6), new BigDecimal("240.00"), true, 1));

        AtomicInteger compteur = new AtomicInteger();
        GenerateurId ids = () -> "R-" + compteur.incrementAndGet();
        Clock horloge = Clock.fixed(Instant.parse("2026-11-24T10:00:00Z"), ZoneOffset.UTC);
        service = new ServiceReservations(offres, reservations, horloge, ids);
        serviceOffres = new ServiceOffres(offres, new InfoHotel("soleil", "Hôtel du Soleil", "Montpellier", 4));
    }

    // ---- recherche -----------------------------------------------------------------------------------

    @Test
    void rechercheFiltreParCapaciteEtPeriode() {
        assertEquals(3, serviceOffres.chercher("Montpellier", null, null, 1).size());
        assertEquals(1, serviceOffres.chercher(null, null, null, 3).size());           // seule la chambre de 4
        assertEquals(2, serviceOffres.chercher(null, D1, D1.plusDays(3), 1).size());   // la 1re période seulement
    }

    @Test
    void uneVilleDifferenteDonneUneListeVideEtPasUneErreur() {
        assertTrue(serviceOffres.chercher("Paris", null, null, 1).isEmpty());
    }

    @Test
    void lesFiltresIncoherentsSontUneRequeteInvalide() {
        assertThrows(RequeteInvalide.class, () -> serviceOffres.chercher(null, D1.plusDays(5), D1, 1));
        assertThrows(RequeteInvalide.class, () -> serviceOffres.chercher(null, D1, D1, 1));
        assertThrows(RequeteInvalide.class, () -> serviceOffres.chercher(null, null, null, 0));
    }

    @Test
    void uneOffreReserveeDisparaitDeLaRechercheMaisResteConsultable() {
        service.creer("AG-01", "O-1", ADA, 2, null);
        assertEquals(2, serviceOffres.chercher(null, null, null, 1).size());
        assertFalse(serviceOffres.parId("O-1").disponible());
        assertThrows(OffreIntrouvable.class, () -> serviceOffres.parId("O-999"));
    }

    // ---- création ---------------------------------------------------------------------------------------

    @Test
    void creerConsommeLOffreEtRendUneReservationConfirmee() {
        var creation = service.creer("AG-01", "O-1", ADA, 2, null);

        assertFalse(creation.rejeu());
        assertEquals(StatutReservation.CONFIRMEE, creation.reservation().statut());
        assertEquals(1, creation.reservation().version());
        assertFalse(offres.contenu.get("O-1").disponible());
        assertEquals(2, offres.contenu.get("O-1").version());
    }

    @Test
    void uneOffreDejaPriseEstUnConflit() {
        service.creer("AG-01", "O-1", ADA, 2, null);
        assertThrows(OffreIndisponible.class, () -> service.creer("AG-02", "O-1", ADA, 2, null));
    }

    @Test
    void uneOffreInexistanteNEstPasUnConflit() {
        // 409 = « l'état s'y oppose » ; ici la référence ne mène nulle part : autre faute, autre code.
        assertThrows(OffreReferenceeInconnue.class, () -> service.creer("AG-01", "O-999", ADA, 2, null));
    }

    @Test
    void parRespectDeLaCapacite() {
        assertThrows(CapaciteDepassee.class, () -> service.creer("AG-01", "O-1", ADA, 3, null));
        assertTrue(offres.contenu.get("O-1").disponible(), "un refus ne doit rien consommer");
    }

    // ---- idempotence ------------------------------------------------------------------------------------------

    @Test
    void lAIdempotenceRejoueSansConsommerDeuxFois() {
        var premiere = service.creer("AG-01", "O-1", ADA, 2, "cle-1");
        var seconde = service.creer("AG-01", "O-1", ADA, 2, "cle-1");

        assertFalse(premiere.rejeu());
        assertTrue(seconde.rejeu());
        assertEquals(premiere.reservation().id(), seconde.reservation().id());
        assertEquals(1, reservations.compter(), "une seule réservation malgré deux appels");
        assertEquals(2, offres.contenu.get("O-1").version(), "l'offre n'a été consommée qu'une fois");
    }

    @Test
    void leRejeuResteValableApresQueLOffreSoitPrise() {
        service.creer("AG-01", "O-1", ADA, 2, "cle-1");
        // Sans l'idempotence, ce deuxième appel serait un 409 : la clé le transforme en rejeu.
        assertTrue(service.creer("AG-01", "O-1", ADA, 2, "cle-1").rejeu());
    }

    @Test
    void laMemeCleAvecUneAutreDemandeEstRefusee() {
        service.creer("AG-01", "O-1", ADA, 2, "cle-1");
        assertThrows(CleIdempotenceReutilisee.class, () -> service.creer("AG-01", "O-2", ADA, 2, "cle-1"));
        assertEquals(1, reservations.compter());
    }

    @Test
    void laCleEstPropreAChaqueAgence() {
        service.creer("AG-01", "O-1", ADA, 2, "cle-1");
        var autre = service.creer("AG-02", "O-2", ADA, 2, "cle-1");
        assertFalse(autre.rejeu());
        assertEquals(2, reservations.compter());
    }

    // ---- lecture et propriété ------------------------------------------------------------------------------------------

    @Test
    void uneAgenceNeLitQueSesReservations() {
        String id = service.creer("AG-01", "O-1", ADA, 2, null).reservation().id();

        assertEquals(id, service.lire("AG-01", id).id());
        assertThrows(AccesInterdit.class, () -> service.lire("AG-02", id));            // 403 : connue, mais pas la sienne
        assertThrows(ReservationIntrouvable.class, () -> service.lire("AG-01", "R-404"));
    }

    // ---- modification conditionnelle ------------------------------------------------------------------------------------------

    @Test
    void modifierExigeUneCondition() {
        String id = service.creer("AG-01", "O-2", ADA, 2, null).reservation().id();
        assertThrows(PreconditionRequise.class, () -> service.remplacer("AG-01", id, ADA, 3, null));
    }

    @Test
    void uneConditionPerimeeEstRefuseeEtN_EcraseRien() {
        String id = service.creer("AG-01", "O-2", ADA, 2, null).reservation().id();
        service.remplacer("AG-01", id, ADA, 3, "\"1\"");                                  // version 1 -> 2

        // Un second lecteur qui détient encore l'ETag "1" ne doit pas écraser la version 2.
        assertThrows(PreconditionEchouee.class,
                () -> service.remplacer("AG-01", id, new Client("Intrus", "i@example.org"), 4, "\"1\""));
        assertEquals(3, service.lire("AG-01", id).personnes());
        assertEquals("Ada Lovelace", service.lire("AG-01", id).client().nom());
    }

    @Test
    void uneModificationValideChangeLaVersion() {
        String id = service.creer("AG-01", "O-2", ADA, 2, null).reservation().id();
        Reservation modifiee = service.remplacer("AG-01", id, new Client("Ada King", "ada@example.org"), 4, "\"1\"");

        assertEquals(2, modifiee.version());
        assertEquals("Ada King", modifiee.client().nom());
        assertEquals(4, modifiee.personnes());
        assertThrows(CapaciteDepassee.class, () -> service.remplacer("AG-01", id, ADA, 5, "\"2\""));
    }

    @Test
    void lAsterisqueLeveLaConditionMaisPasLExigence() {
        String id = service.creer("AG-01", "O-2", ADA, 2, null).reservation().id();
        assertEquals(2, service.remplacer("AG-01", id, ADA, 3, "*").version());
    }

    // ---- annulation logique ------------------------------------------------------------------------------------------

    @Test
    void annulerGardeLaReservationEtLiberLOffre() {
        String id = service.creer("AG-01", "O-1", ADA, 2, null).reservation().id();

        service.annuler("AG-01", id);

        Reservation apres = service.lire("AG-01", id);                 // toujours lisible : annulation LOGIQUE
        assertEquals(StatutReservation.ANNULEE, apres.statut());
        assertTrue(offres.contenu.get("O-1").disponible());
        assertEquals(3, offres.contenu.get("O-1").version());          // prise (2) puis libérée (3)
    }

    @Test
    void annulerDeuxFoisLaisseLeMemeEtatMaisNeRepondPasPareil() {
        String id = service.creer("AG-01", "O-1", ADA, 2, null).reservation().id();
        service.annuler("AG-01", id);
        Reservation apresPremier = service.lire("AG-01", id);

        // Idempotent = même ÉTAT final ; la réponse, elle, change (204 puis 409).
        assertThrows(ReservationDejaAnnulee.class, () -> service.annuler("AG-01", id));
        assertEquals(apresPremier, service.lire("AG-01", id));
    }

    @Test
    void uneReservationAnnuleeNEstPlusModifiable() {
        String id = service.creer("AG-01", "O-1", ADA, 2, null).reservation().id();
        service.annuler("AG-01", id);
        assertThrows(ReservationDejaAnnulee.class, () -> service.remplacer("AG-01", id, ADA, 2, "*"));
    }

    @Test
    void uneOffreLibereePeutEtreReserveeDeNouveau() {
        String id = service.creer("AG-01", "O-1", ADA, 2, null).reservation().id();
        service.annuler("AG-01", id);

        var nouvelle = service.creer("AG-02", "O-1", ADA, 2, null);
        assertNotEquals(id, nouvelle.reservation().id());
        assertEquals(2, reservations.compter());
    }

    @Test
    void uneAgenceNAnnulePasLesReservationsDUneAutre() {
        String id = service.creer("AG-01", "O-1", ADA, 2, null).reservation().id();
        assertThrows(AccesInterdit.class, () -> service.annuler("AG-02", id));
        assertEquals(StatutReservation.CONFIRMEE, service.lire("AG-01", id).statut());
    }

    // ---- authentification ----------------------------------------------------------------------------------------------------

    private static String basic(String identifiant, String secret) {
        return "Basic " + java.util.Base64.getEncoder()
                .encodeToString((identifiant + ":" + secret).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test
    void authentificationParSecret() {
        var auth = new Authentificateur(Map.of("ag-01", "s1", "ag-02", "s2"));

        assertEquals("AG-01", auth.identifier(basic("AG-01", "s1")));
        assertEquals("AG-02", auth.identifier(basic("ag-02", "s2")));
        assertThrows(NonAuthentifie.class, () -> auth.identifier(null));                       // pas d'en-tête
        assertThrows(NonAuthentifie.class, () -> auth.identifier("Bearer abc"));               // autre schéma
        assertThrows(NonAuthentifie.class, () -> auth.identifier("Basic !!!pas-du-base64"));
        assertThrows(NonAuthentifie.class, () -> auth.identifier(basic("AG-01", "faux")));     // mauvais secret
        assertThrows(NonAuthentifie.class, () -> auth.identifier(basic("AG-09", "s1")));       // agence inconnue
    }
}
