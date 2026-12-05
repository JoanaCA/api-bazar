package com.bazar.api_bazar.controller;

import com.bazar.api_bazar.dto.request.LoginRequest;
import com.bazar.api_bazar.dto.request.RegisterRequest;
import com.bazar.api_bazar.dto.response.AuthResponse;
import com.bazar.api_bazar.dto.response.UsuarioResponse;
import com.bazar.api_bazar.exception.ReglaDeNegocioException;
import com.bazar.api_bazar.model.Rol;
import com.bazar.api_bazar.security.RestAccessDeniedHandler;
import com.bazar.api_bazar.security.RestAuthenticationEntryPoint;
import com.bazar.api_bazar.security.SecurityConfig;
import com.bazar.api_bazar.service.IAuthService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, RestAuthenticationEntryPoint.class, RestAccessDeniedHandler.class})
@DisplayName("AuthController (Web)")
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IAuthService authService;

    private static RequestPostProcessor conRol(String rol) {
        return jwt()
                .jwt(j -> j.subject("ana"))
                .authorities(new SimpleGrantedAuthority("ROLE_" + rol));
    }

    @Test
    @DisplayName("POST /api/v1/auth/login válido sin token devuelve 200 y el JWT")
    void login_valido_devuelve200() throws Exception {
        when(authService.login(any(LoginRequest.class)))
                .thenReturn(new AuthResponse("token.jwt.ejemplo", "Bearer", 3600L));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ana\",\"password\":\"ClaveSegura1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("token.jwt.ejemplo"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(3600));
    }

    @Test
    @DisplayName("POST /api/v1/auth/login con datos vacíos devuelve 400")
    void login_invalido_devuelve400() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.username").exists())
                .andExpect(jsonPath("$.errores.password").exists());

        verifyNoInteractions(authService);
    }

    @Test
    @DisplayName("POST /api/v1/auth/login con credenciales incorrectas devuelve 401 ProblemDetail")
    void login_credencialesInvalidas_devuelve401() throws Exception {
        when(authService.login(any(LoginRequest.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ana\",\"password\":\"incorrecta\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("No autenticado"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/register como ADMIN válido devuelve 201")
    void register_comoAdmin_devuelve201() throws Exception {
        when(authService.registrar(any(RegisterRequest.class)))
                .thenReturn(new UsuarioResponse(2L, "luis", Rol.VENDEDOR, true));

        mockMvc.perform(post("/api/v1/auth/register").with(conRol("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"luis\",\"password\":\"ClaveSegura1\",\"rol\":\"VENDEDOR\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idUsuario").value(2))
                .andExpect(jsonPath("$.username").value("luis"))
                .andExpect(jsonPath("$.rol").value("VENDEDOR"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/register como ADMIN con datos inválidos devuelve 400")
    void register_invalido_devuelve400() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register").with(conRol("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ab\",\"password\":\"123\",\"rol\":null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.username").exists())
                .andExpect(jsonPath("$.errores.password").exists())
                .andExpect(jsonPath("$.errores.rol").exists());

        verifyNoInteractions(authService);
    }

    @Test
    @DisplayName("POST /api/v1/auth/register con username duplicado devuelve 409")
    void register_duplicado_devuelve409() throws Exception {
        when(authService.registrar(any(RegisterRequest.class)))
                .thenThrow(new ReglaDeNegocioException("Ya existe un usuario con el nombre luis"));

        mockMvc.perform(post("/api/v1/auth/register").with(conRol("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"luis\",\"password\":\"ClaveSegura1\",\"rol\":\"VENDEDOR\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Regla de negocio incumplida"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/register como VENDEDOR devuelve 403")
    void register_comoVendedor_devuelve403() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register").with(conRol("VENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"luis\",\"password\":\"ClaveSegura1\",\"rol\":\"VENDEDOR\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Acceso denegado"));

        verifyNoInteractions(authService);
    }

    @Test
    @DisplayName("POST /api/v1/auth/register sin token devuelve 401")
    void register_sinToken_devuelve401() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"luis\",\"password\":\"ClaveSegura1\",\"rol\":\"VENDEDOR\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("No autenticado"));

        verifyNoInteractions(authService);
    }

    @Test
    @DisplayName("GET /api/v1/auth/me autenticado devuelve 200 con los datos del usuario")
    void me_autenticado_devuelve200() throws Exception {
        when(authService.obtenerActual("ana"))
                .thenReturn(new UsuarioResponse(1L, "ana", Rol.ADMIN, true));

        mockMvc.perform(get("/api/v1/auth/me").with(conRol("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ana"))
                .andExpect(jsonPath("$.rol").value("ADMIN"));
    }

    @Test
    @DisplayName("GET /api/v1/auth/me sin token devuelve 401")
    void me_sinToken_devuelve401() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("No autenticado"));

        verifyNoInteractions(authService);
    }
}
