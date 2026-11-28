package hai704i.hotel.api.securite;

import hai704i.hotel.service.Authentificateur;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 Authentifie l'agence AVANT d'entrer dans le contrôleur
 */
public class AuthentificationInterceptor implements HandlerInterceptor {

    public static final String ATTRIBUT_AGENCE = "agenceAuthentifiee";

    private final Authentificateur authentificateur;

    public AuthentificationInterceptor(Authentificateur authentificateur) {
        this.authentificateur = authentificateur;
    }

    @Override
    public boolean preHandle(HttpServletRequest requete, HttpServletResponse reponse, Object handler) {
        String agence = authentificateur.identifier(requete.getHeader(HttpHeaders.AUTHORIZATION));
        requete.setAttribute(ATTRIBUT_AGENCE, agence);
        return true;
    }
}
