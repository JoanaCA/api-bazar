package com.bazar.api_bazar.security;

import com.bazar.api_bazar.model.Rol;
import com.bazar.api_bazar.model.Usuario;
import com.bazar.api_bazar.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("UsuarioDetailsService")
class UsuarioDetailsServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    private UsuarioDetailsService service;

    @BeforeEach
    void setUp() {
        service = new UsuarioDetailsService(usuarioRepository);
    }

    @Test
    @DisplayName("carga el usuario con su hash y el rol con prefijo ROLE_")
    void loadUserByUsername_devuelveUserDetails() {
        Usuario ana = new Usuario();
        ana.setUsername("ana");
        ana.setPassword("$2a$10$hash");
        ana.setRol(Rol.ADMIN);
        ana.setActivo(true);
        when(usuarioRepository.findByUsername("ana")).thenReturn(Optional.of(ana));

        UserDetails detalles = service.loadUserByUsername("ana");

        assertThat(detalles.getUsername()).isEqualTo("ana");
        assertThat(detalles.getPassword()).isEqualTo("$2a$10$hash");
        assertThat(detalles.isEnabled()).isTrue();
        assertThat(detalles.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_ADMIN");
    }

    @Test
    @DisplayName("un usuario inactivo queda marcado como deshabilitado")
    void loadUserByUsername_inactivo_quedaDeshabilitado() {
        Usuario inactivo = new Usuario();
        inactivo.setUsername("baja");
        inactivo.setPassword("$2a$10$hash");
        inactivo.setRol(Rol.VENDEDOR);
        inactivo.setActivo(false);
        when(usuarioRepository.findByUsername("baja")).thenReturn(Optional.of(inactivo));

        UserDetails detalles = service.loadUserByUsername("baja");

        assertThat(detalles.isEnabled()).isFalse();
    }

    @Test
    @DisplayName("si no existe el usuario lanza UsernameNotFoundException")
    void loadUserByUsername_inexistente_lanzaExcepcion() {
        when(usuarioRepository.findByUsername("nadie")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadUserByUsername("nadie"))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}
