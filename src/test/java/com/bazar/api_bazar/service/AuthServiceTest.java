package com.bazar.api_bazar.service;

import com.bazar.api_bazar.dto.request.LoginRequest;
import com.bazar.api_bazar.dto.request.RegisterRequest;
import com.bazar.api_bazar.dto.response.AuthResponse;
import com.bazar.api_bazar.dto.response.UsuarioResponse;
import com.bazar.api_bazar.exception.RecursoNoEncontradoException;
import com.bazar.api_bazar.exception.ReglaDeNegocioException;
import com.bazar.api_bazar.model.Rol;
import com.bazar.api_bazar.model.Usuario;
import com.bazar.api_bazar.repository.UsuarioRepository;
import com.bazar.api_bazar.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthService")
class AuthServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private JwtService jwtService;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(usuarioRepository, passwordEncoder, authenticationManager, jwtService);
    }

    @Test
    @DisplayName("login válido autentica y devuelve el JWT con su tipo y expiración")
    void login_valido_devuelveToken() {
        Authentication autenticado = new UsernamePasswordAuthenticationToken(
                "ana", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        when(authenticationManager.authenticate(any())).thenReturn(autenticado);
        when(jwtService.generarToken("ana", Rol.ADMIN)).thenReturn("jwt-firmado");
        when(jwtService.expiracionSegundos()).thenReturn(3600L);

        AuthResponse respuesta = service.login(new LoginRequest(" ana ", "secreto123"));

        assertThat(respuesta).isEqualTo(new AuthResponse("jwt-firmado", "Bearer", 3600L));
    }

    @Test
    @DisplayName("login con credenciales inválidas propaga AuthenticationException sin emitir token")
    void login_credencialesInvalidas_lanzaExcepcion() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThatThrownBy(() -> service.login(new LoginRequest("ana", "mal")))
                .isInstanceOf(BadCredentialsException.class);

        verifyNoInteractions(jwtService);
    }

    @Test
    @DisplayName("login de usuario inactivo propaga DisabledException sin emitir token")
    void login_usuarioInactivo_lanzaExcepcion() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new DisabledException("User is disabled"));

        assertThatThrownBy(() -> service.login(new LoginRequest("ana", "secreto123")))
                .isInstanceOf(DisabledException.class);

        verifyNoInteractions(jwtService);
    }

    @Test
    @DisplayName("registrar guarda la contraseña hasheada con BCrypt y nunca en texto plano")
    void registrar_hasheaContrasenaYGuarda() {
        when(usuarioRepository.existsByUsername("luis")).thenReturn(false);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            u.setIdUsuario(2L);
            return u;
        });

        UsuarioResponse respuesta = service.registrar(new RegisterRequest(" luis ", "MiClaveSegura1", Rol.VENDEDOR));

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        Usuario guardado = captor.getValue();

        assertThat(guardado.getUsername()).isEqualTo("luis");
        assertThat(guardado.getPassword()).isNotEqualTo("MiClaveSegura1");
        assertThat(passwordEncoder.matches("MiClaveSegura1", guardado.getPassword())).isTrue();
        assertThat(guardado.getRol()).isEqualTo(Rol.VENDEDOR);
        assertThat(guardado.isActivo()).isTrue();
        assertThat(respuesta).isEqualTo(new UsuarioResponse(2L, "luis", Rol.VENDEDOR, true));
    }

    @Test
    @DisplayName("registrar con username duplicado lanza ReglaDeNegocioException y no guarda")
    void registrar_usernameDuplicado_lanzaReglaDeNegocio() {
        when(usuarioRepository.existsByUsername("ana")).thenReturn(true);

        assertThatThrownBy(() -> service.registrar(new RegisterRequest("ana", "MiClaveSegura1", Rol.VENDEDOR)))
                .isInstanceOf(ReglaDeNegocioException.class)
                .hasMessageContaining("ana");

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("obtenerActual devuelve los datos públicos del usuario sin contraseña")
    void obtenerActual_devuelveUsuario() {
        Usuario ana = new Usuario();
        ana.setIdUsuario(1L);
        ana.setUsername("ana");
        ana.setPassword("$2a$10$hash");
        ana.setRol(Rol.ADMIN);
        ana.setActivo(true);
        when(usuarioRepository.findByUsername("ana")).thenReturn(Optional.of(ana));

        UsuarioResponse respuesta = service.obtenerActual("ana");

        assertThat(respuesta).isEqualTo(new UsuarioResponse(1L, "ana", Rol.ADMIN, true));
    }

    @Test
    @DisplayName("obtenerActual si no existe lanza RecursoNoEncontradoException")
    void obtenerActual_inexistente_lanzaNoEncontrado() {
        when(usuarioRepository.findByUsername("fantasma")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.obtenerActual("fantasma"))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }
}
