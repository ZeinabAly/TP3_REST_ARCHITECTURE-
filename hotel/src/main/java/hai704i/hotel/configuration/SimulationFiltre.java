package hai704i.hotel.configuration;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 Sert UNIQUEMENT à démontrer les défaillances de l'étape A6, sans toucher au code :

   --hotel.simulation.latence-ms=5000 : l'hôtel devient LENT
   --hotel.simulation.erreur500=true : l'hôtel répond 500 à tout
 */
@Component
public class SimulationFiltre extends OncePerRequestFilter {

    private final HotelProprietes.Simulation simulation;

    SimulationFiltre(HotelProprietes proprietes) {
        this.simulation = proprietes.simulation();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest requete) {
        boolean inactif = simulation.latenceMs() <= 0 && !simulation.erreur500();
        return inactif || !requete.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requete, HttpServletResponse reponse, FilterChain chaine)
            throws ServletException, IOException {
        if (simulation.latenceMs() > 0) {
            try {
                Thread.sleep(simulation.latenceMs());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (simulation.erreur500()) {
            reponse.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            reponse.setCharacterEncoding("UTF-8");
            reponse.setContentType("application/problem+json");
            reponse.getWriter().write("{\"type\":\"https://hai704i.umontpellier.fr/probleme/panne-simulee\","
                    + "\"title\":\"Panne simulée\",\"status\":500,"
                    + "\"detail\":\"cet hôtel est configuré pour répondre 500\"}");
            return;
        }
        chaine.doFilter(requete, reponse);
    }
}
