package hai704i.comparateur.cli;

import hai704i.comparateur.service.Comparateur;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.Charset;

/**
 Branche la Console sur le clavier et l'écran au démarrage de l'application.
 Quand la console rend la main, le runner se termine et, faute de serveur web, la JVM s'arrête.
 */
// [Bonus F - Interface graphique] Active la CLI par défaut (matchIfMissing = true) tant que comparateur.interface != gui.
@Component
@ConditionalOnProperty(name = "comparateur.interface", havingValue = "cli", matchIfMissing = true)
public class LancementConsole implements ApplicationRunner {

    private final Comparateur comparateur;

    LancementConsole(Comparateur comparateur) {
        this.comparateur = comparateur;
    }

    @Override
    public void run(ApplicationArguments args) {
        // Java 22+ expose stdin.encoding (page de code de la console) ; avant, on prend l'encodage par défaut.
        String propriete = System.getProperty("stdin.encoding");
        Charset jeu = propriete != null ? Charset.forName(propriete) : Charset.defaultCharset();
        new Console(comparateur, new BufferedReader(new InputStreamReader(System.in, jeu)), System.out).executer();
    }
}
