package com.bazar.api_bazar.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.List;

/**
 * Configuración de seguridad bajo el prefijo {@code bazar.security}.
 * {@code JWT_SECRET} es obligatorio y debe tener al menos 32 caracteres (256 bits para HS256);
 * si falta o es más corto, la aplicación falla al arrancar.
 */
@Validated
@ConfigurationProperties(prefix = "bazar.security")
public record SecurityProperties(
        @Valid @NotNull Jwt jwt,
        @DefaultValue Admin admin,
        @DefaultValue Cors cors
) {

    public SecurityProperties {
        admin = admin != null ? admin : new Admin("", "");
        cors = cors != null ? cors : new Cors(List.of());
    }

    public record Jwt(
            @NotBlank(message = "JWT_SECRET es obligatorio y debe tener al menos 32 caracteres")
            @Size(min = 32, message = "JWT_SECRET debe tener al menos 32 caracteres (256 bits para HS256)")
            String secret,

            @NotNull
            @DefaultValue("PT1H")
            Duration expiracion
    ) {
        public Jwt {
            expiracion = expiracion != null ? expiracion : Duration.ofHours(1);
        }
    }

    public record Admin(
            @DefaultValue("") String username,
            @DefaultValue("") String password
    ) {
        public Admin {
            username = username != null ? username : "";
            password = password != null ? password : "";
        }
    }

    public record Cors(@DefaultValue List<String> origenesPermitidos) {
        public Cors {
            origenesPermitidos = origenesPermitidos != null ? List.copyOf(origenesPermitidos) : List.of();
        }
    }
}
