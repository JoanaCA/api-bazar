package com.bazar.api_bazar.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Usuario (dominio)")
class UsuarioTest {

    private static Usuario usuario(Long id) {
        Usuario usuario = new Usuario();
        usuario.setIdUsuario(id);
        usuario.setUsername("user" + id);
        usuario.setPassword("hash");
        usuario.setRol(Rol.VENDEDOR);
        return usuario;
    }

    @Test
    @DisplayName("Un usuario nuevo arranca activo")
    void usuarioNuevo_arrancaActivo() {
        assertThat(new Usuario().isActivo()).isTrue();
    }

    @Test
    @DisplayName("equals compara por id y no considera iguales dos entidades sin id")
    void equals_comparaPorId() {
        Usuario a = usuario(1L);
        Usuario b = usuario(1L);
        b.setUsername("otro");
        Usuario distinto = usuario(2L);
        Usuario sinId1 = new Usuario();
        Usuario sinId2 = new Usuario();

        assertThat(a)
                .isEqualTo(a)
                .isEqualTo(b)
                .hasSameHashCodeAs(b)
                .isNotEqualTo(distinto)
                .isNotEqualTo(sinId1)
                .isNotEqualTo("no soy usuario");
        assertThat(sinId1).isNotEqualTo(sinId2);
    }
}
