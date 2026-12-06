package com.bazar.api_bazar.security;

import com.bazar.api_bazar.config.SecurityProperties;
import com.bazar.api_bazar.model.Rol;
import com.bazar.api_bazar.model.Usuario;
import com.bazar.api_bazar.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Crea el primer usuario {@code ADMIN} al arrancar si no existe ningún usuario en la base y se definieron
 * {@code ADMIN_USERNAME} y {@code ADMIN_PASSWORD}. Nunca usa contraseñas por defecto.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecurityProperties properties;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (usuarioRepository.count() > 0) {
            return;
        }
        String username = properties.admin().username().trim();
        String password = properties.admin().password();
        if (username.isEmpty() || password.isBlank()) {
            log.warn("No hay usuarios registrados y faltan ADMIN_USERNAME / ADMIN_PASSWORD; "
                    + "no se creó el administrador inicial.");
            return;
        }

        Usuario admin = new Usuario();
        admin.setUsername(username);
        admin.setPassword(passwordEncoder.encode(password));
        admin.setRol(Rol.ADMIN);
        admin.setActivo(true);
        usuarioRepository.save(admin);
        log.info("Usuario administrador inicial '{}' creado.", admin.getUsername());
    }
}
