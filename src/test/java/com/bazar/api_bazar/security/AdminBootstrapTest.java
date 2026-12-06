package com.bazar.api_bazar.security;

import com.bazar.api_bazar.config.SecurityProperties;
import com.bazar.api_bazar.model.Rol;
import com.bazar.api_bazar.model.Usuario;
import com.bazar.api_bazar.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AdminBootstrap")
class AdminBootstrapTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private static SecurityProperties props(String username, String password) {
        return new SecurityProperties(
                new SecurityProperties.Jwt("clave-secreta-de-al-menos-32-caracteres-X", Duration.ofHours(1)),
                new SecurityProperties.Admin(username, password),
                new SecurityProperties.Cors(List.of()));
    }

    @Test
    @DisplayName("crea el ADMIN inicial si no hay usuarios y están definidas las variables")
    void sinUsuariosYConVariables_creaAdmin() {
        when(usuarioRepository.count()).thenReturn(0L);
        AdminBootstrap bootstrap = new AdminBootstrap(usuarioRepository, passwordEncoder, props("admin", "ClaveAdmin123"));

        bootstrap.run(new DefaultApplicationArguments());

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        Usuario creado = captor.getValue();
        assertThat(creado.getUsername()).isEqualTo("admin");
        assertThat(creado.getRol()).isEqualTo(Rol.ADMIN);
        assertThat(creado.isActivo()).isTrue();
        assertThat(passwordEncoder.matches("ClaveAdmin123", creado.getPassword())).isTrue();
    }

    @Test
    @DisplayName("no hace nada si ya existen usuarios en la base")
    void conUsuariosExistentes_noCreaNada() {
        when(usuarioRepository.count()).thenReturn(1L);
        AdminBootstrap bootstrap = new AdminBootstrap(usuarioRepository, passwordEncoder, props("admin", "ClaveAdmin123"));

        bootstrap.run(new DefaultApplicationArguments());

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("no crea ningún usuario por defecto si faltan ADMIN_USERNAME o ADMIN_PASSWORD")
    void sinVariables_noCreaNada() {
        when(usuarioRepository.count()).thenReturn(0L);

        new AdminBootstrap(usuarioRepository, passwordEncoder, props("", "ClaveAdmin123"))
                .run(new DefaultApplicationArguments());
        new AdminBootstrap(usuarioRepository, passwordEncoder, props("admin", "   "))
                .run(new DefaultApplicationArguments());

        verify(usuarioRepository, never()).save(any());
    }
}
