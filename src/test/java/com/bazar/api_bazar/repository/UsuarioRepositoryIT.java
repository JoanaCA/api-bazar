package com.bazar.api_bazar.repository;

import com.bazar.api_bazar.model.Rol;
import com.bazar.api_bazar.model.Usuario;
import com.bazar.api_bazar.support.AbstractMySqlTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@DisplayName("UsuarioRepository (MySQL)")
class UsuarioRepositoryIT extends AbstractMySqlTest {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private TestEntityManager entityManager;

    private Usuario nuevo(String username, Rol rol) {
        Usuario usuario = new Usuario();
        usuario.setUsername(username);
        usuario.setPassword("$2a$10$hashDePrueba");
        usuario.setRol(rol);
        return usuario;
    }

    @Test
    @DisplayName("findByUsername devuelve el usuario con su rol y estado, y vacío si no existe")
    void findByUsername() {
        usuarioRepository.save(nuevo("ana", Rol.ADMIN));
        entityManager.flush();
        entityManager.clear();

        assertThat(usuarioRepository.findByUsername("ana")).hasValueSatisfying(u -> {
            assertThat(u.getRol()).isEqualTo(Rol.ADMIN);
            assertThat(u.isActivo()).isTrue();
            assertThat(u.getIdUsuario()).isNotNull();
        });
        assertThat(usuarioRepository.findByUsername("inexistente")).isEmpty();
    }

    @Test
    @DisplayName("existsByUsername detecta usuarios existentes y ausentes")
    void existsByUsername() {
        usuarioRepository.save(nuevo("luis", Rol.VENDEDOR));
        entityManager.flush();

        assertThat(usuarioRepository.existsByUsername("luis")).isTrue();
        assertThat(usuarioRepository.existsByUsername("nadie")).isFalse();
    }

    @Test
    @DisplayName("La base rechaza un username duplicado")
    void usernameDuplicado_loRechazaLaBase() {
        usuarioRepository.saveAndFlush(nuevo("repetido", Rol.VENDEDOR));

        assertThatThrownBy(() -> usuarioRepository.saveAndFlush(nuevo("repetido", Rol.ADMIN)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
