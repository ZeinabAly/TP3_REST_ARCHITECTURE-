package hai704i.comparateur.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 Les agences interrogées sont une PROPRIÉTÉ : en ajouter une est une ligne de configuration, pas une recompilation.
 */
@ConfigurationProperties(prefix = "comparateur")
public record ComparateurProprietes(long delaiMs, List<Agence> agences) {

    public record Agence(String code, String url) { }

    public ComparateurProprietes {
        delaiMs = delaiMs <= 0 ? 3000 : delaiMs;
        agences = agences == null ? List.of() : List.copyOf(agences);
    }
}
