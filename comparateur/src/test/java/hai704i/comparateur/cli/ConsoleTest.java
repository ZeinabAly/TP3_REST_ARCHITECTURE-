package hai704i.comparateur.cli;

import hai704i.comparateur.service.Comparateur;
import hai704i.comparateur.service.ErreurAgence.Panne;
import hai704i.comparateur.service.ErreurAgence.Raison;
import hai704i.comparateur.service.ErreurAgence.Refus;
import hai704i.comparateur.service.FausseAgence;
import hai704i.comparateur.service.Modele.Nature;
import hai704i.comparateur.service.PasserelleAgence;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import static hai704i.comparateur.service.FausseAgence.offre;
import static org.junit.jupiter.api.Assertions.*;

/**
 * La CLI jouée SANS clavier ni réseau : on lui fournit le texte qu'un utilisateur taperait, on lit ce qu'elle écrit.
 * Chaque test est un parcours utilisateur complet.
 */
class ConsoleTest {

    private static Comparateur comparateur(Object... paires) {
        Map<String, PasserelleAgence> m = new LinkedHashMap<>();
        for (int i = 0; i < paires.length; i += 2) {
            m.put((String) paires[i], (PasserelleAgence) paires[i + 1]);
        }
        return new Comparateur(m, Runnable::run);
    }

    /** Joue une session : chaque ligne de {@code saisies} est une ligne tapée. Rend tout ce que la CLI a affiché. */
    private static String jouer(Comparateur comparateur, String... saisies) {
        ByteArrayOutputStream octets = new ByteArrayOutputStream();
        PrintStream sortie = new PrintStream(octets, true, StandardCharsets.UTF_8);
        var entree = new BufferedReader(new StringReader(String.join("\n", saisies) + "\n"));
        new Console(comparateur, entree, sortie).executer();
        return octets.toString(StandardCharsets.UTF_8);
    }

    private static FausseAgence agenceAvecDeuxPrix(String prix) {
        return new FausseAgence().avec(offre("soleil:O-1001", "Hôtel du Soleil", "101", prix));
    }

    @Test
    void parcoursCompletRechercherPuisReserverChoisitLaMoinsChereParDefaut() {
        var ag1 = agenceAvecDeuxPrix("264.00");
        var ag2 = agenceAvecDeuxPrix("300.00");

        String ecran = jouer(comparateur("AG-01", ag1, "AG-02", ag2),
                "1", "", "", "", "",            // rechercher : tous filtres vides
                "2", "1", "",                    // réserver la chambre 1, agence par défaut
                "Ada Lovelace", "ada@example.org", "2", "o",
                "0");

        assertTrue(ecran.contains("264,00 €"), ecran);
        assertTrue(ecran.contains("300,00 €"));
        assertTrue(ecran.contains("<- meilleur prix"));
        assertTrue(ecran.contains("Réservation confirmée."));
        assertTrue(ecran.contains("Référence : AG-01/soleil:R-1"), "la référence dit quelle agence a pris la réservation");
        assertEquals(1, ag1.appelsReserver);
        assertEquals(0, ag2.appelsReserver);
    }

    @Test
    void onPeutChoisirUneAutreAgenceQueLaMoinsChere() {
        var ag1 = agenceAvecDeuxPrix("264.00");
        var ag2 = agenceAvecDeuxPrix("300.00");

        String ecran = jouer(comparateur("AG-01", ag1, "AG-02", ag2),
                "1", "", "", "", "",
                "2", "1", "2",                   // agence n°2 dans la liste (la plus chère)
                "Ada", "ada@example.org", "", "o",
                "0");

        assertTrue(ecran.contains("Agence proposant") || ecran.contains("Agences proposant"));
        assertEquals(0, ag1.appelsReserver);
        assertEquals(1, ag2.appelsReserver);
    }

    @Test
    void uneReponseCaduqueProposeDeReessayerAvecLaMemeCle() {
        var ag = agenceAvecDeuxPrix("264.00");
        ag.fauteUneFoisSurReserver = new Panne(Nature.LENT, "délai d'attente dépassé", null);

        String ecran = jouer(comparateur("AG-01", ag),
                "1", "", "", "", "",
                "2", "1",                        // une seule agence : pas de question sur l'agence
                "Ada", "ada@example.org", "2", "o",
                "o",                             // « Réessayer ? » -> oui
                "0");

        assertTrue(ecran.contains("PEUT-ÊTRE"), "l'issue est incertaine : la CLI le dit");
        assertTrue(ecran.contains("Réservation confirmée."));
        assertEquals(2, ag.appelsReserver);
        assertEquals(ag.clesRecues.get(0), ag.clesRecues.get(1), "le réessai porte LA MÊME clé : pas de doublon possible");
    }

    @Test
    void renoncerApresUneReponsePerdueNeReessaiePasEtConseilleDeVerifier() {
        var ag = agenceAvecDeuxPrix("264.00");
        ag.fauteUneFoisSurReserver = new Panne(Nature.INJOIGNABLE, "Connection refused", null);

        String ecran = jouer(comparateur("AG-01", ag),
                "1", "", "", "", "",
                "2", "1", "Ada", "ada@example.org", "2", "o",
                "n",
                "0");

        assertEquals(1, ag.appelsReserver);
        assertTrue(ecran.contains("choix 3"), "elle renvoie vers la consultation pour vérifier");
    }

    @Test
    void unRejeuReconnuEstDitSansAlarmer() {
        var ag = agenceAvecDeuxPrix("264.00");
        ag.rejeu = true;

        String ecran = jouer(comparateur("AG-01", ag),
                "1", "", "", "", "", "2", "1", "Ada", "ada@example.org", "2", "o", "0");

        assertTrue(ecran.contains("aucun doublon"));
        assertFalse(ecran.contains("Réservation confirmée."));
    }

    @Test
    void uneAgenceAbsenteEstSignaleeSansEmpecherLAffichage() {
        var vivante = agenceAvecDeuxPrix("264.00");
        var absente = new FausseAgence();
        absente.faute = new Panne(Nature.INJOIGNABLE, "Connection refused", null);

        String ecran = jouer(comparateur("AG-01", vivante, "AG-ABSENTE", absente), "1", "", "", "", "", "0");

        assertTrue(ecran.contains("264,00 €"));
        assertTrue(ecran.contains("résultat incomplet"));
        assertTrue(ecran.contains("AG-ABSENTE : injoignable"));
    }

    @Test
    void siToutesLesAgencesSontTombeesLUtilisateurLeSaitEtPeutContinuer() {
        var a = new FausseAgence();
        a.faute = new Panne(Nature.LENT, "délai dépassé", null);

        String ecran = jouer(comparateur("AG-01", a), "1", "", "", "", "", "2", "0");

        assertTrue(ecran.contains("Aucune agence n'a pu répondre"));
        assertTrue(ecran.contains("trop lente"));
        assertTrue(ecran.contains("Faites d'abord une recherche"), "réserver sans résultat est refusé poliment");
        assertTrue(ecran.contains("Au revoir."));
    }

    @Test
    void lesSaisiesInvalidesSontRedemandeesSansPlanter() {
        var ag = agenceAvecDeuxPrix("264.00");

        String ecran = jouer(comparateur("AG-01", ag),
                "1", "", "pas-une-date", "2027-01-04", "", "trois", "2", "0");

        assertTrue(ecran.contains("Date invalide"));
        assertTrue(ecran.contains("Entrez un nombre entier."));
        assertTrue(ecran.contains("Hôtel du Soleil"));
    }

    @Test
    void lesRefusSontDitsSansCodeDeStatut() {
        var ag = new FausseAgence();
        ag.faute = new Refus(Raison.CONFLIT, "la réservation est déjà annulée");

        String ecran = jouer(comparateur("AG-01", ag), "5", "AG-01/soleil:R-1", "o", "0");

        assertTrue(ecran.contains("conflit avec l'état actuel"));
        assertTrue(ecran.contains("déjà annulée"));
        for (String code : new String[] {"404", "409", "412", "422", "428", "502", "504"}) {
            assertFalse(ecran.contains(code), "la CLI ne connaît aucun code de statut : " + code);
        }
    }

    @Test
    void modifierRelitDabordEtRenvoieLaVersionLue() {
        var ag = new FausseAgence();

        String ecran = jouer(comparateur("AG-01", ag),
                "4", "AG-01/soleil:R-7", "", "", "3",   // garde nom et courriel, passe à 3 personnes
                "0");

        assertTrue(ecran.contains("Réservation modifiée."));
        assertEquals("\"1\"", ag.dernierEtagRecu, "la modification est conditionnée à la version qu'on vient de lire");
    }

    @Test
    void uneReservationAnnuleeNEstPlusModifiable() {
        var ag = new FausseAgence();
        ag.statut = "ANNULEE";

        String ecran = jouer(comparateur("AG-01", ag), "4", "AG-01/soleil:R-7", "0");

        assertTrue(ecran.contains("n'est plus modifiable"));
        assertEquals(null, ag.dernierEtagRecu, "aucune écriture n'a été tentée");
    }

    @Test
    void consulterRelitLaChambreChezChaqueAgenceEtMontreLaPhoto() {
        var ag1 = agenceAvecDeuxPrix("264.00");
        var ag2 = agenceAvecDeuxPrix("300.00");

        String ecran = jouer(comparateur("AG-01", ag1, "AG-02", ag2),
                "1", "", "", "", "",
                "6", "1",
                "0");

        assertTrue(ecran.contains("AG-01    264,00 €, disponible"), ecran);
        assertTrue(ecran.contains("AG-02    300,00 €, disponible"));
        assertTrue(ecran.contains("Photo    : image/jpeg, 1 octets"));
    }

    @Test
    void consulterDitQuelleAgenceNeRepondPlusSansMasquerLesAutres() {
        var ag1 = agenceAvecDeuxPrix("264.00");
        var ag2 = agenceAvecDeuxPrix("300.00");

        ag2.fauteSurOffre = new Panne(Nature.LENT, "délai d'attente dépassé", null);   // elle tombe APRÈS la recherche
        String ecran = jouer(comparateur("AG-01", ag1, "AG-02", ag2), "1", "", "", "", "", "6", "1", "0");

        assertTrue(ecran.contains("AG-01    264,00 €, disponible"));
        assertTrue(ecran.contains("AG-02 : pas de réponse (LENT"));
    }

    @Test
    void laFinDeLEntreeArreteProprementSansBoucler() {
        String ecran = jouer(comparateur("AG-01", new FausseAgence()));   // une seule ligne vide, puis plus rien
        assertTrue(ecran.contains("Fin de l'entrée"));
    }
}
