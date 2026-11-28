package hai704i.hotel.configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import io.swagger.v3.core.converter.ModelConverters;
import org.springframework.http.ProblemDetail;


// [Bonus C - OpenAPI] Configuration de la documentation OpenAPI 3, de la sécurité HTTP Basic
// et du format d'erreur standardisé application/problem+json (RFC 9457) sur tous les codes 4xx/5xx.
@Configuration
public class ConfigurationOpenApi {

    @Bean
    public OpenAPI openApiHotel() {
        final String schemaSecurite = "basicAuth";
        return new OpenAPI()
                .info(new Info()
                        .title("API REST Hôtel")
                        .version("1.0.0")
                        .description("Catalogue d'offres et gestion des réservations d'un hôtel (HAI704I)."))
                .addSecurityItem(new SecurityRequirement().addList(schemaSecurite))
                .components(new Components()
                        .addSecuritySchemes(schemaSecurite, new SecurityScheme()
                                .name(schemaSecurite)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("basic")));
    }

    @Bean
    public OpenApiCustomizer personnaliserErreursProblemJson() {
        return openApi -> {
            // [Bonus C - OpenAPI] Enregistrement explicite du schéma Spring ProblemDetail (RFC 9457)
            // dans #/components/schemas afin que les références $ref des erreurs 4xx/5xx soient valides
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
