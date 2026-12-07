package com.bazar.api_bazar.config;

import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.core.converter.ResolvedSchema;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.ProblemDetail;

import java.util.List;

/**
 * Configuración de OpenAPI 3 / Swagger UI con esquema Bearer JWT y respuestas de seguridad estándar.
 */
@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH = "bearerAuth";
    private static final String PROBLEM_JSON = "application/problem+json";
    private static final String PROBLEM_DETAIL_REF = "#/components/schemas/ProblemDetail";

    @Bean
    public OpenAPI apiBazarOpenApi() {
        Components components = new Components()
                .addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Token JWT obtenido en POST /api/v1/auth/login"));

        ResolvedSchema problemDetail = ModelConverters.getInstance()
                .resolveAsResolvedSchema(new AnnotatedType(ProblemDetail.class));
        if (problemDetail.schema != null) {
            components.addSchemas("ProblemDetail", problemDetail.schema);
        }
        if (problemDetail.referencedSchemas != null) {
            problemDetail.referencedSchemas.forEach(components::addSchemas);
        }

        return new OpenAPI()
                .info(new Info()
                        .title("API Bazar")
                        .version("v1")
                        .description("API REST para la gestión de productos, clientes y ventas de un bazar, "
                                + "con control de stock y autenticación JWT.")
                        .contact(new Contact()
                                .name("JoanaCA")
                                .url("https://github.com/JoanaCA/api-bazar")))
                .components(components)
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
    }

    @Bean
    public OperationCustomizer respuestasDeSeguridadCustomizer() {
        return (operation, handlerMethod) -> {
            ApiResponses responses = operation.getResponses();
            if (responses == null) {
                responses = new ApiResponses();
                operation.setResponses(responses);
            }

            SecurityRequirements annotation = handlerMethod.getMethodAnnotation(SecurityRequirements.class);
            if (annotation != null && annotation.value().length == 0) {
                operation.setSecurity(List.of());
                responses.putIfAbsent("401", crearRespuestaProblemDetail(
                        "Credenciales inválidas o usuario inactivo"));
                return operation;
            }

            responses.putIfAbsent("401", crearRespuestaProblemDetail(
                    "No autenticado — token ausente, inválido o expirado"));
            responses.putIfAbsent("403", crearRespuestaProblemDetail(
                    "Acceso denegado — permisos insuficientes"));
            return operation;
        };
    }

    private static ApiResponse crearRespuestaProblemDetail(String descripcion) {
        return new ApiResponse()
                .description(descripcion)
                .content(new Content().addMediaType(PROBLEM_JSON,
                        new MediaType().schema(new Schema<>().$ref(PROBLEM_DETAIL_REF))));
    }
}
