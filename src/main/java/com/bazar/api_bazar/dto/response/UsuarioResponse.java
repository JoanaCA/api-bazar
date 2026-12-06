package com.bazar.api_bazar.dto.response;

import com.bazar.api_bazar.model.Rol;

public record UsuarioResponse(
        Long idUsuario,
        String username,
        Rol rol,
        boolean activo
) {
}
