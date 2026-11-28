package hai704i.agence.configuration;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 Tout ce qui distingue deux agences et tout ce qui désigne les hôtels, est une PROPRIÉTÉ :
 ajouter un hôtel ou lancer une seconde agence ne demande aucune recompilation
 */
@ConfigurationProperties(prefix = "agence")
public record AgenceProprietes(String id,
                               String nom,
                               String secret,
                               BigDecimal margePourcent,
                               long delaiMs,
                               List<Hotel> hotels) {

    public record Hotel(String code, String url, String secret) { }

    public AgenceProprietes {
        margePourcent = margePourcent == null ? BigDecimal.ZERO : margePourcent;
        delaiMs = delaiMs <= 0 ? 2000 : delaiMs;
        hotels = hotels == null ? List.of() : List.copyOf(hotels);
    }
}
