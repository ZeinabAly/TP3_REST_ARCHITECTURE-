package hai704i.hotel.api.securite;

import hai704i.hotel.service.Authentificateur;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Branche l'authentification sur les réservations (les offres restent publiques : c'est un catalogue). */
@Configuration
public class ConfigurationWeb implements WebMvcConfigurer {

    private final Authentificateur authentificateur;

    ConfigurationWeb(Authentificateur authentificateur)
    {
        this.authentificateur = authentificateur;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registre) {
        registre.addInterceptor(new AuthentificationInterceptor(authentificateur))
                .addPathPatterns("/api/v1/reservations", "/api/v1/reservations/**");
    }
}
