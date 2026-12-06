package com.bazar.api_bazar.service;

import com.bazar.api_bazar.dto.request.LoginRequest;
import com.bazar.api_bazar.dto.request.RegisterRequest;
import com.bazar.api_bazar.dto.response.AuthResponse;
import com.bazar.api_bazar.dto.response.UsuarioResponse;

public interface IAuthService {

    AuthResponse login(LoginRequest request);

    UsuarioResponse registrar(RegisterRequest request);

    UsuarioResponse obtenerActual(String username);
}
