package hai704i.hotel.configuration;

import hai704i.hotel.domaine.InfoHotel;
import hai704i.hotel.service.Authentificateur;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** Les objets que le métier reçoit, fabriqués à partir de la configuration. */
@Configuration
public class ConfigurationHotel {

    @Bean
    Clock horloge() {
        return Clock.systemUTC();
    }

    @Bean
    InfoHotel infoHotel(HotelProprietes p) {
        return new InfoHotel(p.code(), p.nom(), p.ville(), p.etoiles());
    }

    @Bean
    Authentificateur authentificateur(HotelProprietes p) {
        return new Authentificateur(p.agences());
    }
}
