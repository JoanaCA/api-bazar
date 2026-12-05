package com.bazar.api_bazar.integration;

import com.bazar.api_bazar.config.SecurityProperties;
import com.bazar.api_bazar.model.Rol;
import com.bazar.api_bazar.model.Usuario;
import com.bazar.api_bazar.repository.ClienteRepository;
import com.bazar.api_bazar.repository.ProductoRepository;
import com.bazar.api_bazar.repository.UsuarioRepository;
import com.bazar.api_bazar.repository.VentaRepository;
import com.bazar.api_bazar.security.JwtService;
import com.bazar.api_bazar.security.SecurityConfig;
import com.bazar.api_bazar.support.AbstractMySqlTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Prueba punta a punta de autenticación, hash BCrypt en MySQL real, validación JWT y autorización RBAC.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Seguridad y autenticación JWT (MySQL real)")
class AuthIT extends AbstractMySqlTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private VentaRepository ventaRepository;

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtService jwtService;

    @BeforeEach
    @AfterEach
    void limpiarBaseDeDatos() {
        ventaRepository.deleteAll();
        productoRepository.deleteAll();
        clienteRepository.deleteAll();
        usuarioRepository.deleteAll();
    }

    private Usuario crearUsuario(String username, String passwordPlana, Rol rol, boolean activo) {
        Usuario u = new Usuario();
        u.setUsername(username);
        u.setPassword(passwordEncoder.encode(passwordPlana));
        u.setRol(rol);
        u.setActivo(activo);
        return usuarioRepository.save(u);
    }

    private String loginYObtenerBearer(String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn();
        String token = JsonPath.read(res.getResponse().getContentAsString(), "$.accessToken");
        return "Bearer " + token;
    }

    @Test
    @DisplayName("ADMIN registra VENDEDOR (BCrypt en BD); VENDEDOR lee pero recibe 403 en rutas de admin")
    void flujoCompletoAdminYVendedor() throws Exception {
        crearUsuario("admin", "AdminClave123", Rol.ADMIN, true);
        String adminBearer = loginYObtenerBearer("admin", "AdminClave123");

        // El admin registra un vendedor
        mockMvc.perform(post("/api/v1/auth/register")
                        .header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"vendedor1\",\"password\":\"Vendedor123\",\"rol\":\"VENDEDOR\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("vendedor1"))
                .andExpect(jsonPath("$.rol").value("VENDEDOR"));

        // La contraseña quedó hasheada con BCrypt en MySQL, nunca en texto plano
        Usuario guardado = usuarioRepository.findByUsername("vendedor1").orElseThrow();
        assertThat(guardado.getPassword()).startsWith("$2");
        assertThat(guardado.getPassword()).isNotEqualTo("Vendedor123");
        assertThat(passwordEncoder.matches("Vendedor123", guardado.getPassword())).isTrue();

        // El vendedor inicia sesión y puede consultar su perfil y productos
        String vendedorBearer = loginYObtenerBearer("vendedor1", "Vendedor123");
        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", vendedorBearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("vendedor1"));
        mockMvc.perform(get("/api/v1/productos").header("Authorization", vendedorBearer))
                .andExpect(status().isOk());

        // El vendedor recibe 403 ProblemDetail en rutas reservadas para ADMIN
        mockMvc.perform(post("/api/v1/productos")
                        .header("Authorization", vendedorBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Taza\",\"marca\":\"Acme\",\"costo\":100.00,\"cantidadDisponible\":5}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Acceso denegado"));
        mockMvc.perform(delete("/api/v1/clientes/1").header("Authorization", vendedorBearer))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/ventas/1").header("Authorization", vendedorBearer))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/ventas/reportes/mayor").header("Authorization", vendedorBearer))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/auth/register")
                        .header("Authorization", vendedorBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"otro\",\"password\":\"ClaveSegura1\",\"rol\":\"VENDEDOR\"}"))
                .andExpect(status().isForbidden());

        // El admin sí puede crear productos y consultar reportes
        mockMvc.perform(post("/api/v1/productos")
                        .header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Taza\",\"marca\":\"Acme\",\"costo\":100.00,\"cantidadDisponible\":5}"))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/ventas/reportes/dia/2026-01-15").header("Authorization", adminBearer))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Login fallido devuelve exactamente el mismo 401 si falla la contraseña o no existe el usuario")
    void loginFallido_noPermiteEnumerarUsuarios() throws Exception {
        crearUsuario("ana", "ClaveCorrecta1", Rol.VENDEDOR, true);

        MvcResult claveMala = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ana\",\"password\":\"ClaveIncorrecta\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("No autenticado"))
                .andReturn();

        MvcResult usuarioInexistente = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"fantasma\",\"password\":\"ClaveIncorrecta\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("No autenticado"))
                .andReturn();

        String detalle1 = JsonPath.read(claveMala.getResponse().getContentAsString(), "$.detail");
        String detalle2 = JsonPath.read(usuarioInexistente.getResponse().getContentAsString(), "$.detail");
        assertThat(detalle1).isEqualTo(detalle2);
    }

    @Test
    @DisplayName("Un usuario inactivo no puede iniciar sesión")
    void usuarioInactivo_recibe401() throws Exception {
        crearUsuario("baja", "ClaveSegura1", Rol.VENDEDOR, false);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"baja\",\"password\":\"ClaveSegura1\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("No autenticado"));
    }

    @Test
    @DisplayName("Tokens expirados, manipulados o firmados con otro secreto reciben 401 ProblemDetail")
    void tokensInvalidos_reciben401() throws Exception {
        // Expirado (emitido hace 2 horas con vencimiento hace 1 hora)
        Instant hace2h = Instant.now().minus(Duration.ofHours(2));
        JwtClaimsSet claimsExpirados = JwtClaimsSet.builder()
                .issuer("api-bazar")
                .issuedAt(hace2h)
                .expiresAt(hace2h.plus(Duration.ofHours(1)))
                .subject("ana")
                .claim("roles", List.of("ADMIN"))
                .build();
        String expirado = jwtEncoder.encode(
                JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claimsExpirados))
                .getTokenValue();

        mockMvc.perform(get("/api/v1/productos").header("Authorization", "Bearer " + expirado))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("No autenticado"));

        // Manipulado
        String valido = jwtService.generarToken("ana", Rol.ADMIN);
        String manipulado = valido.substring(0, valido.length() - 2) + "XX";
        mockMvc.perform(get("/api/v1/productos").header("Authorization", "Bearer " + manipulado))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("No autenticado"));

        // Firmado con otro secreto
        SecurityProperties otroSecreto = new SecurityProperties(
                new SecurityProperties.Jwt("otro-secreto-distinto-de-al-menos-32-chars", Duration.ofHours(1)),
                null, null);
        JwtEncoder otroEncoder = new SecurityConfig().jwtEncoder(otroSecreto);
        String deOtroSecreto = new JwtService(otroEncoder, otroSecreto).generarToken("ana", Rol.ADMIN);

        mockMvc.perform(get("/api/v1/productos").header("Authorization", "Bearer " + deOtroSecreto))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("No autenticado"));
    }
}
