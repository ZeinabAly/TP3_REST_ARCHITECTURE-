package hai704i.agence.configuration;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import hai704i.agence.client.ClientHotel;
import hai704i.agence.service.PasserelleHotel;
import hai704i.agence.service.ServiceAgence;

/**
  Assemble l'agence à partir de la configuration : une passerelle HTTP par hôtel déclaré, le service qui les compose.
  C'est ici que le métier (ServiceAgence) rencontre le transport (ClientHotel).
 */
@Configuration
public class ConfigurationAgence {

    private static final Logger JOURNAL = LoggerFactory.getLogger(ConfigurationAgence.class);

    /** Threads dédiés à l'interrogation des hôtels : nommés (lisibles dans un journal) et démons (n'empêchent pas l'arrêt). */
    @Bean(destroyMethod = "shutdown")
    ExecutorService executeurHotels() {
        AtomicInteger compteur = new AtomicInteger();
        ThreadFactory usine = r -> {
            Thread t = new Thread(r, "agence-hotel-" + compteur.incrementAndGet());
            t.setDaemon(true);
            return t;
        };
        return Executors.newFixedThreadPool(16, usine);
    }

    @Bean
    ServiceAgence serviceAgence(AgenceProprietes p, RestClient.Builder builder, ExecutorService executeurHotels) {
        Map<String, PasserelleHotel> passerelles = new LinkedHashMap<>();
        Duration delai = Duration.ofMillis(p.delaiMs());
        for (AgenceProprietes.Hotel h : p.hotels()) {
            if (passerelles.containsKey(h.code())) {
                throw new IllegalStateException("code d'hôtel en double dans la configuration : " + h.code());
            }
            String secret = h.secret() != null && !h.secret().isBlank() ? h.secret() : p.secret();
            passerelles.put(h.code(), new ClientHotel(builder, h.url(), delai, p.id(), secret));
        }
        JOURNAL.info("Agence {} ({}) : marge {} %, délai {} ms, hôtels {}", p.id(), p.nom(), p.margePourcent(),
                p.delaiMs(), p.hotels().stream().map(h -> h.code() + "=" + h.url()).toList());
        return new ServiceAgence(passerelles, p.margePourcent(), executeurHotels);
    }
}
