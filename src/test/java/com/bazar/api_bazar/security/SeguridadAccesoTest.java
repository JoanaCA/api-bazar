package com.bazar.api_bazar.security;

import com.bazar.api_bazar.controller.AuthController;
import com.bazar.api_bazar.controller.ClienteController;
import com.bazar.api_bazar.controller.ProductoController;
import com.bazar.api_bazar.controller.VentaController;
import com.bazar.api_bazar.dto.response.AuthResponse;
import com.bazar.api_bazar.dto.response.ClienteResponse;
import com.bazar.api_bazar.dto.response.MayorVentaResponse;
import com.bazar.api_bazar.dto.response.ProductoResponse;
import com.bazar.api_bazar.dto.response.UsuarioResponse;
import com.bazar.api_bazar.dto.response.VentaResponse;
import com.bazar.api_bazar.dto.response.VentasDiaResponse;
import com.bazar.api_bazar.model.Rol;
import com.bazar.api_bazar.service.IAuthService;
import com.bazar.api_bazar.service.IClienteService;
import com.bazar.api_bazar.service.IProductoService;
import com.bazar.api_bazar.service.IVentaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifica la matriz completa de autorización (endpoint × rol) contra el {@link SecurityConfig} real.
 */
@WebMvcTest({AuthController.class, ProductoController.class, ClienteController.class, VentaController.class})
@Import({SecurityConfig.class, RestAuthenticationEntryPoint.class, RestAccessDeniedHandler.class})
@DisplayName("Matriz de acceso RBAC")
class SeguridadAccesoTest {

    private static final String LOGIN_JSON = "{\"username\":\"ana\",\"password\":\"ClaveSegura1\"}";
    private static final String REGISTER_JSON = "{\"username\":\"luis\",\"password\":\"ClaveSegura1\",\"rol\":\"VENDEDOR\"}";
    private static final String PRODUCTO_JSON = "{\"nombre\":\"Taza\",\"marca\":\"Acme\",\"costo\":100.50,\"cantidadDisponible\":10}";
    private static final String CLIENTE_JSON = "{\"nombre\":\"Ana\",\"apellido\":\"Perez\",\"dni\":\"30123456\"}";
    private static final String VENTA_JSON = "{\"clienteId\":1,\"items\":[{\"productoId\":1,\"cantidad\":1}]}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IAuthService authService;
    @MockitoBean
    private IProductoService productoService;
    @MockitoBean
    private IClienteService clienteService;
    @MockitoBean
    private IVentaService ventaService;

    @BeforeEach
    void prepararStubs() {
        when(authService.login(any())).thenReturn(new AuthResponse("jwt", "Bearer", 3600L));
        when(authService.registrar(any())).thenReturn(new UsuarioResponse(2L, "luis", Rol.VENDEDOR, true));
        when(authService.obtenerActual(anyString())).thenReturn(new UsuarioResponse(1L, "ana", Rol.ADMIN, true));

        ProductoResponse prod = new ProductoResponse(1L, "Taza", "Acme", BigDecimal.TEN, 10);
        when(productoService.crear(any())).thenReturn(prod);
        when(productoService.listar(any())).thenReturn(Page.empty());
        when(productoService.listarStockBajo(any())).thenReturn(Page.empty());
        when(productoService.obtener(anyLong())).thenReturn(prod);
        when(productoService.actualizar(anyLong(), any())).thenReturn(prod);

        ClienteResponse cli = new ClienteResponse(1L, "Ana", "Perez", "30123456");
        when(clienteService.crear(any())).thenReturn(cli);
        when(clienteService.listar(any())).thenReturn(Page.empty());
        when(clienteService.obtener(anyLong())).thenReturn(cli);
        when(clienteService.actualizar(anyLong(), any())).thenReturn(cli);

        VentaResponse ven = new VentaResponse(1L, LocalDate.now(), BigDecimal.TEN, 1L, "Ana", "Perez", List.of());
        when(ventaService.crear(any())).thenReturn(ven);
        when(ventaService.listar(any())).thenReturn(Page.empty());
        when(ventaService.obtener(anyLong())).thenReturn(ven);
        when(ventaService.actualizar(anyLong(), any())).thenReturn(ven);
        when(ventaService.listarProductos(anyLong())).thenReturn(List.of());
        when(ventaService.totalesPorDia(any())).thenReturn(new VentasDiaResponse(BigDecimal.ZERO, 0L));
        when(ventaService.mayorVenta()).thenReturn(new MayorVentaResponse(1L, BigDecimal.TEN, 1, "Ana", "Perez"));
    }

    static Stream<Arguments> matrizDePermisos() {
        return Stream.of(
                // Autenticación
                caso(HttpMethod.POST, "/api/v1/auth/login", LOGIN_JSON, 200, 200, 200),
                caso(HttpMethod.GET, "/api/v1/auth/me", null, 401, 200, 200),
                caso(HttpMethod.POST, "/api/v1/auth/register", REGISTER_JSON, 401, 403, 201),

                // Productos
                caso(HttpMethod.GET, "/api/v1/productos", null, 401, 200, 200),
                caso(HttpMethod.GET, "/api/v1/productos/1", null, 401, 200, 200),
                caso(HttpMethod.GET, "/api/v1/productos/stock-bajo", null, 401, 200, 200),
                caso(HttpMethod.POST, "/api/v1/productos", PRODUCTO_JSON, 401, 403, 201),
                caso(HttpMethod.PUT, "/api/v1/productos/1", PRODUCTO_JSON, 401, 403, 200),
                caso(HttpMethod.DELETE, "/api/v1/productos/1", null, 401, 403, 204),

                // Clientes
                caso(HttpMethod.GET, "/api/v1/clientes", null, 401, 200, 200),
                caso(HttpMethod.GET, "/api/v1/clientes/1", null, 401, 200, 200),
                caso(HttpMethod.POST, "/api/v1/clientes", CLIENTE_JSON, 401, 201, 201),
                caso(HttpMethod.PUT, "/api/v1/clientes/1", CLIENTE_JSON, 401, 200, 200),
                caso(HttpMethod.DELETE, "/api/v1/clientes/1", null, 401, 403, 204),

                // Ventas y reportes
                caso(HttpMethod.GET, "/api/v1/ventas", null, 401, 200, 200),
                caso(HttpMethod.GET, "/api/v1/ventas/1", null, 401, 200, 200),
                caso(HttpMethod.GET, "/api/v1/ventas/1/productos", null, 401, 200, 200),
                caso(HttpMethod.POST, "/api/v1/ventas", VENTA_JSON, 401, 201, 201),
                caso(HttpMethod.PUT, "/api/v1/ventas/1", VENTA_JSON, 401, 200, 200),
                caso(HttpMethod.DELETE, "/api/v1/ventas/1", null, 401, 403, 204),
                caso(HttpMethod.GET, "/api/v1/ventas/reportes/dia/2026-01-15", null, 401, 403, 200),
                caso(HttpMethod.GET, "/api/v1/ventas/reportes/mayor", null, 401, 403, 200),

                // Denegar por defecto rutas desconocidas
                caso(HttpMethod.GET, "/api/v1/desconocida", null, 401, 403, 403)
        ).flatMap(s -> s);
    }

    private static Stream<Arguments> caso(HttpMethod metodo, String ruta, String body,
                                          int sinToken, int vendedor, int admin) {
        return Stream.of(
                Arguments.of(metodo, ruta, body, "ANONIMO", sinToken),
                Arguments.of(metodo, ruta, body, "VENDEDOR", vendedor),
                Arguments.of(metodo, ruta, body, "ADMIN", admin)
        );
    }

    @ParameterizedTest(name = "{0} {1} como {3} -> {4}")
    @MethodSource("matrizDePermisos")
    void accesoSegunRol(HttpMethod metodo, String ruta, String body, String actor, int statusEsperado)
            throws Exception {
        MockHttpServletRequestBuilder req = request(metodo, ruta);
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        if (!"ANONIMO".equals(actor)) {
            req.with(jwt()
                    .jwt(j -> j.subject("usuario"))
                    .authorities(new SimpleGrantedAuthority("ROLE_" + actor)));
        }

        mockMvc.perform(req).andExpect(status().is(statusEsperado));
    }
}
