package hai704i.hotel.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 Tout ce qui distingue deux hôtels est une PROPRIÉTÉ, pas une constante du code :
 lancer un second hôtel ne demande aucune recompilation, seulement un autre fichier de config.
 */
@ConfigurationProperties(prefix = "hotel")
public record HotelProprietes(String code,
                              String nom,
                              String ville,
                              int etoiles,
                              List<Chambre> chambres,
                              Catalogue catalogue,
                              Map<String, String> agences,
                              Simulation simulation) {

    public record Chambre(String numero, int capacite, BigDecimal prixNuit) { }

    public record Catalogue(LocalDate debut, int creneaux, int nuits) { }

    public record Simulation(long latenceMs, boolean erreur500) { }

    /** Valeurs par défaut : une propriété absente ne doit jamais produire un null au milieu du code. */
    public HotelProprietes {
        chambres = chambres == null ? List.of() : List.copyOf(chambres);
        catalogue = catalogue == null ? new Catalogue(LocalDate.of(2027, 1, 4), 6, 3) : catalogue;
        simulation = simulation == null ? new Simulation(0, false) : simulation;
        Map<String, String> normalisees = new HashMap<>();
        if (agences != null) {
            agences.forEach((id, secret) -> normalisees.put(id.toLowerCase(Locale.ROOT), secret));
        }
        agences = Map.copyOf(normalisees);
    }
}
