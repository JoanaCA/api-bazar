package com.bazar.api_bazar.security;

import com.bazar.api_bazar.controller.AuthController;
import com.bazar.api_bazar.controller.ClienteController;
import com.bazar.api_bazar.controller.ProductoController;
import com.bazar.api_bazar.controller.VentaController;
import com.bazar.api_bazar.service.IAuthService;
import com.bazar.api_bazar.service.IClienteService;
import com.bazar.api_bazar.service.IProductoService;
import com.bazar.api_bazar.service.IVentaService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Red de seguridad contra olvidos: recorre todos los endpoints registrados en Spring MVC
 * y falla si alguno (fuera de {@code /auth/login}) responde distinto de 401 sin token.
 */
@WebMvcTest({AuthController.class, ProductoController.class, ClienteController.class, VentaController.class})
@Import({SecurityConfig.class, RestAuthenticationEntryPoint.class, RestAccessDeniedHandler.class})
@DisplayName("Cobertura de reglas de seguridad (denegar por defecto)")
class CoberturaDeReglasTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    @MockitoBean
    private IAuthService authService;
    @MockitoBean
    private IProductoService productoService;
    @MockitoBean
    private IClienteService clienteService;
    @MockitoBean
    private IVentaService ventaService;

    @Test
    @DisplayName("Todo endpoint bajo /api/v1 (salvo POST /auth/login) exige autenticación")
    void todosLosEndpointsExigenAutenticacion() throws Exception {
        int verificados = 0;

        for (RequestMappingInfo info : mappings.getHandlerMethods().keySet()) {
            Set<String> patrones = info.getPatternValues();
            Set<RequestMethod> metodos = info.getMethodsCondition().getMethods();

            for (String patron : patrones) {
                if (!patron.startsWith("/api/v1")) {
                    continue;
                }
                for (RequestMethod metodo : metodos) {
                    if (metodo == RequestMethod.POST && "/api/v1/auth/login".equals(patron)) {
                        continue;
                    }
                    String ruta = patron.replaceAll("\\{[^}]*fecha[^}]*\\}", "2026-01-15")
                            .replaceAll("\\{[^}]+\\}", "1");
                    MockHttpServletRequestBuilder req = request(HttpMethod.valueOf(metodo.name()), ruta);
                    if (metodo == RequestMethod.POST || metodo == RequestMethod.PUT) {
                        req.contentType(MediaType.APPLICATION_JSON).content("{}");
                    }
                    mockMvc.perform(req)
                            .andExpect(status().isUnauthorized());
                    verificados++;
                }
            }
        }

        assertThat(verificados).isGreaterThanOrEqualTo(20);
    }
}
