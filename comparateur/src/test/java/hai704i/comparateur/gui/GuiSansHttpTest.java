package hai704i.comparateur.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import hai704i.comparateur.service.ErreurAgence.Panne;
import hai704i.comparateur.service.ErreurAgence.Raison;
import hai704i.comparateur.service.ErreurAgence.Refus;
import hai704i.comparateur.service.Modele.Incident;
import hai704i.comparateur.service.Modele.Nature;

/**
 * Point de contrôle F : « l'interface graphique n'effectue aucun appel HTTP elle-même ».
 * On le vérifie sur les SOURCES du paquet gui : aucune référence au transport, à RestClient, ni à la couche client.
 */
class GuiSansHttpTest {

    private static final Path SOURCES = Path.of("src/main/java/hai704i/comparateur/gui");
    private static final List<String> INTERDITS = List.of("RestClient", "java.net", "hai704i.comparateur.client",
            "org.springframework.web", "HttpURLConnection", "HttpClient", "http://", "https://", "/api/v1");

    @Test
    void aucuneClasseDeLInterfaceGraphiqueNeTouchePasAuReseau() throws IOException {
        try (Stream<Path> fichiers = Files.list(SOURCES)) {
            List<Path> java = fichiers.filter(f -> f.toString().endsWith(".java")).toList();
            assertTrue(java.size() >= 3, "les sources de l'interface sont introuvables depuis " + Path.of("").toAbsolutePath());
            for (Path f : java) {
                if (f.getFileName().toString().equals("GuiSansHttpTest.java")) {
                    continue;
                }
                String contenu = Files.readString(f);
                for (String interdit : INTERDITS) {
                    assertFalse(contenu.contains(interdit), f.getFileName() + " ne doit pas contenir « " + interdit + " »");
                }
            }
        }
    }

    @Test
    void lesPhrasesAffichiesNeContiennentAucunCodeDeStatut() {
        String[] phrases = {
            Libelles.motif(new Refus(Raison.CONFLIT, "déjà annulée")),
            Libelles.motif(new Refus(Raison.VERSION_PERIMEE, "x")),
            Libelles.panne(new Panne(Nature.LENT, "délai", null)),
            Libelles.panne(new Panne(Nature.AMONT_INDISPONIBLE, "hôtels", null)),
            Libelles.incident(new Incident("AG-02", Nature.INJOIGNABLE, "Connection refused"))};
        for (String p : phrases) {
            for (String code : new String[] {"404", "409", "412", "422", "428", "502", "504"}) {
                assertFalse(p.contains(code), p);
            }
        }
        assertEquals("AG-02 : injoignable (Connection refused)", phrases[4]);
    }

    @Test
    void lePrixEstFormateALaFrancaise() {
        String s = Libelles.prix(new BigDecimal("264.00"));
        assertTrue(s.contains("264,00") && s.contains("€"), s);
    }
}
