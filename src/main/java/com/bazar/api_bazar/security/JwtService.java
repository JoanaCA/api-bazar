package com.bazar.api_bazar.security;

import com.bazar.api_bazar.config.SecurityProperties;
import com.bazar.api_bazar.model.Rol;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Emite tokens JWT firmados con HS256. La validación en cada request entrante la realiza
 * {@link org.springframework.security.oauth2.jwt.JwtDecoder} dentro del filtro de Resource Server.
 */
@Service
public class JwtService {

    private final JwtEncoder jwtEncoder;
    private final SecurityProperties properties;
    private final Clock clock;

    @Autowired
    public JwtService(JwtEncoder jwtEncoder, SecurityProperties properties) {
        this(jwtEncoder, properties, Clock.systemUTC());
    }

    JwtService(JwtEncoder jwtEncoder, SecurityProperties properties, Clock clock) {
        this.jwtEncoder = jwtEncoder;
        this.properties = properties;
        this.clock = clock;
    }

    public String generarToken(String username, Rol rol) {
        Instant ahora = Instant.now(clock);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("api-bazar")
                .issuedAt(ahora)
                .expiresAt(ahora.plus(properties.jwt().expiracion()))
                .subject(username)
                .claim("roles", List.of(rol.name()))
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    public long expiracionSegundos() {
        return properties.jwt().expiracion().toSeconds();
    }
}
