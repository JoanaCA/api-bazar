package com.bazar.api_bazar.integration;

import com.bazar.api_bazar.support.AbstractMySqlTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifica que el contrato OpenAPI 3 y Swagger UI estén disponibles sin token
 * y reflejen correctamente la seguridad JWT y los esquemas de respuesta.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Documentación OpenAPI y Swagger UI")
class DocumentacionIT extends AbstractMySqlTest {

    private static final Set<String> METODOS_HTTP = Set.of("get", "post", "put", "delete", "patch");

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("GET /v3/api-docs es público, expone bearerAuth, ProblemDetail y 401/403 en rutas protegidas")
    void apiDocs_exponeContratoCompletoYSeguridad() throws Exception {
        MvcResult result = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("API Bazar"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.schemas.ProblemDetail").exists())
                .andReturn();

        String json = result.getResponse().getContentAsString();
        Map<String, Map<String, Object>> paths = JsonPath.read(json, "$.paths");

        assertThat(paths).containsKeys(
                "/api/v1/auth/login",
                "/api/v1/auth/register",
                "/api/v1/auth/me",
                "/api/v1/productos",
                "/api/v1/clientes",
                "/api/v1/ventas",
                "/api/v1/ventas/reportes/mayor"
        );

        int operacionesVerificadas = 0;
        for (Map.Entry<String, Map<String, Object>> entry : paths.entrySet()) {
            String path = entry.getKey();
            if (!path.startsWith("/api/v1")) {
                continue;
            }
            for (Map.Entry<String, Object> opEntry : entry.getValue().entrySet()) {
                String metodo = opEntry.getKey();
                if (!METODOS_HTTP.contains(metodo)) {
                    continue;
                }
                @SuppressWarnings("unchecked")
                Map<String, Object> operacion = (Map<String, Object>) opEntry.getValue();
                assertThat((String) operacion.get("summary")).isNotBlank();

                @SuppressWarnings("unchecked")
                Map<String, Object> responses = (Map<String, Object>) operacion.get("responses");
                if ("/api/v1/auth/login".equals(path) && "post".equals(metodo)) {
                    assertThat((List<?>) operacion.get("security")).isEmpty();
                    assertThat(responses).containsKey("401");
                } else {
                    assertThat(responses)
                            .as("La operación %s %s debe documentar 401 y 403", metodo, path)
                            .containsKeys("401", "403");
                }
                operacionesVerificadas++;
            }
        }
        assertThat(operacionesVerificadas).isGreaterThanOrEqualTo(20);

        // Verifica cómo se documenta la paginación (PageSerializationMode.VIA_DTO -> content + page)
        String refSchemaProductos = JsonPath.read(
                json,
                "$.paths['/api/v1/productos'].get.responses['200'].content['*/*'].schema.$ref"
        );
        String nombreSchema = refSchemaProductos.substring(refSchemaProductos.lastIndexOf('/') + 1);
        Map<String, Object> propiedadesPaginado = JsonPath.read(
                json,
                "$.components.schemas['" + nombreSchema + "'].properties"
        );
        assertThat(propiedadesPaginado).containsKeys("content", "page");
    }

    @Test
    @DisplayName("Swagger UI responde 200 en /swagger-ui/index.html y redirige desde /swagger-ui.html sin token")
    void swaggerUi_accesibleSinToken() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection());
    }
}
