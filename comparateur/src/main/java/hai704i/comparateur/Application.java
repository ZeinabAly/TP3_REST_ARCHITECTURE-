package hai704i.comparateur;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** Point d'entrée du comparateur : démarre la CLI ou l'interface graphique selon comparateur.interface */
@SpringBootApplication
@ConfigurationPropertiesScan
public class Application {

    public static void main(String[] args) {
        // [Bonus F - Interface graphique] Désactivation du mode headless pour permettre l'ouverture de la fenêtre Swing.
        SpringApplication app = new SpringApplication(Application.class);
        app.setHeadless(false);
        app.run(args);
    }
}
