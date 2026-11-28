package hai704i.agence.configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import io.swagger.v3.core.converter.ModelConverters;
import org.springframework.http.ProblemDetail;



// [Bonus C - OpenAPI] Documentation OpenAPI 3 de l'agence et typage application/problem+json pour les erreurs 4xx/5xx.
@Configuration
public class ConfigurationOpenApi {

    @Bean
    public OpenAPI openApiAgence() {
        return new OpenAPI()
                .info(new Info()
                        .title("API REST Agence")
                        .version("1.0.0")
                        .description("Agrégation d'offres hôtelières et relais de réservations (HAI704I)."));
    }

    @Bean
    public OpenApiCustomizer personnaliserErreursProblemJson() {
        return openApi -> {
            // [Bonus C - OpenAPI] Enregistrement explicite du schéma Spring ProblemDetail (RFC 9457)
            // dans #/components/schemas afin que les références $ref des erreurs 4xx/5xx soient valides.
            if (openApi.getComponents() == null) openApi.setComponents(new Components());
            openApi.getComponents().getSchemas().putAll(
                    ModelConverters.getInstance().read(ProblemDetail.class)
            );
            openApi.getPaths().values().forEach(pathItem ->
                    pathItem.readOperations().forEach(operation ->
                            operation.getResponses().forEach((code, reponse) -> {
                                if (code.startsWith("4") || code.startsWith("5")) {
                                    reponse.setContent(new Content().addMediaType(
                                            "application/problem+json",
                                            new MediaType().schema(new Schema<>().$ref("#/components/schemas/ProblemDetail"))
                                    ));
                                }
                            })
                    )
            );
        };
    }

}
