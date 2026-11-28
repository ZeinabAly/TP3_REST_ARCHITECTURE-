package hai704i.comparateur.configuration;

import hai704i.comparateur.client.ClientAgence;
import hai704i.comparateur.service.Comparateur;
import hai704i.comparateur.service.PasserelleAgence;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/** Assemble le comparateur : une passerelle HTTP par agence déclarée, le service qui les compose. */
@Configuration
public class ConfigurationComparateur {

    @Bean(destroyMethod = "shutdown")
    ExecutorService executeurAgences() {
        AtomicInteger compteur = new AtomicInteger();
        ThreadFactory usine = r -> {
            Thread t = new Thread(r, "comparateur-agence-" + compteur.incrementAndGet());
            t.setDaemon(true);
            return t;
        };
        return Executors.newFixedThreadPool(8, usine);
    }

    @Bean
    Comparateur comparateur(ComparateurProprietes p, RestClient.Builder builder, ExecutorService executeurAgences) {
        Map<String, PasserelleAgence> passerelles = new LinkedHashMap<>();
        Duration delai = Duration.ofMillis(p.delaiMs());
        for (ComparateurProprietes.Agence a : p.agences()) {
            if (passerelles.containsKey(a.code())) {
                throw new IllegalStateException("code d'agence en double dans la configuration : " + a.code());
            }
            passerelles.put(a.code(), new ClientAgence(builder, a.url(), delai));
        }
        return new Comparateur(passerelles, executeurAgences);
    }
}
