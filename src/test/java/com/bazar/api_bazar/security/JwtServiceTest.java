package com.bazar.api_bazar.security;

import com.bazar.api_bazar.config.SecurityProperties;
import com.bazar.api_bazar.model.Rol;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidationException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("JwtService")
class JwtServiceTest {

    private static final String SECRETO_A = "clave-secreta-de-al-menos-32-caracteres-A";
    private static final String SECRETO_B = "clave-secreta-de-al-menos-32-caracteres-B";

    private final SecurityConfig securityConfig = new SecurityConfig();

    private SecurityProperties propiedades(String secreto, Duration expiracion) {
        return new SecurityProperties(
                new SecurityProperties.Jwt(secreto, expiracion),
                new SecurityProperties.Admin("", ""),
                new SecurityProperties.Cors(List.of()));
    }

    @Test
    @DisplayName("genera un token HS256 válido con sub, iss, roles y expiración")
    void generarToken_claimsYFirmaValida() {
        SecurityProperties props = propiedades(SECRETO_A, Duration.ofHours(1));
        Instant fijo = Instant.parse("2026-12-01T12:00:00Z");
        Clock reloj = Clock.fixed(fijo, ZoneOffset.UTC);

        JwtService jwtService = new JwtService(securityConfig.jwtEncoder(props), props, reloj);
        String tokenConRelojFijo = jwtService.generarToken("ana", Rol.ADMIN);

        assertThat(jwtService.expiracionSegundos()).isEqualTo(3600L);
        assertThat(tokenConRelojFijo.split("\\.")).hasSize(3);

        JwtService real = new JwtService(securityConfig.jwtEncoder(props), props);
        Jwt decodificado = securityConfig.jwtDecoder(props).decode(real.generarToken("ana", Rol.ADMIN));

        assertThat(decodificado.getSubject()).isEqualTo("ana");
        assertThat(decodificado.getClaimAsString("iss")).isEqualTo("api-bazar");
        assertThat(decodificado.getClaimAsStringList("roles")).containsExactly("ADMIN");
        assertThat(Duration.between(decodificado.getIssuedAt(), decodificado.getExpiresAt()))
                .isEqualTo(Duration.ofHours(1));
    }

    @Test
    @DisplayName("un token vencido es rechazado por el JwtDecoder")
    void tokenExpirado_esRechazado() {
        SecurityProperties props = propiedades(SECRETO_A, Duration.ofMinutes(5));
        Clock haceDosHoras = Clock.fixed(Instant.now().minus(Duration.ofHours(2)), ZoneOffset.UTC);
        JwtService jwtService = new JwtService(securityConfig.jwtEncoder(props), props, haceDosHoras);

        String tokenExpirado = jwtService.generarToken("ana", Rol.VENDEDOR);
        JwtDecoder decoder = securityConfig.jwtDecoder(props);

        assertThatThrownBy(() -> decoder.decode(tokenExpirado))
                .isInstanceOf(JwtValidationException.class);
    }

    @Test
    @DisplayName("un token manipulado es rechazado")
    void tokenManipulado_esRechazado() {
        SecurityProperties props = propiedades(SECRETO_A, Duration.ofHours(1));
        JwtService jwtService = new JwtService(securityConfig.jwtEncoder(props), props);
        String[] partes = jwtService.generarToken("ana", Rol.VENDEDOR).split("\\.");

        // Altera un carácter de la firma
        String firmaAlterada = partes[2].startsWith("A")
                ? "B" + partes[2].substring(1)
                : "A" + partes[2].substring(1);
        String manipulado = partes[0] + "." + partes[1] + "." + firmaAlterada;
        JwtDecoder decoder = securityConfig.jwtDecoder(props);

        assertThatThrownBy(() -> decoder.decode(manipulado))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("un token firmado con otro secreto es rechazado")
    void tokenConOtroSecreto_esRechazado() {
        SecurityProperties propsA = propiedades(SECRETO_A, Duration.ofHours(1));
        SecurityProperties propsB = propiedades(SECRETO_B, Duration.ofHours(1));

        JwtService serviceA = new JwtService(securityConfig.jwtEncoder(propsA), propsA);
        String tokenDeA = serviceA.generarToken("ana", Rol.ADMIN);
        JwtDecoder decoderB = securityConfig.jwtDecoder(propsB);

        assertThatThrownBy(() -> decoderB.decode(tokenDeA))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("un JWT_SECRET menor a 32 caracteres o vacío falla la validación de propiedades")
    void secretoCortoOVacio_fallaValidacion() {
        try (ValidatorFactory fabrica = Validation.buildDefaultValidatorFactory()) {
            Validator validator = fabrica.getValidator();

            assertThat(validator.validate(propiedades("", Duration.ofHours(1)))).isNotEmpty();
            assertThat(validator.validate(propiedades("demasiado-corto", Duration.ofHours(1)))).isNotEmpty();
            assertThat(validator.validate(propiedades(SECRETO_A, Duration.ofHours(1)))).isEmpty();
        }
    }
}
