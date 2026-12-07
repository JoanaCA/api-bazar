package com.bazar.api_bazar.integration;

import com.bazar.api_bazar.model.Rol;
import com.bazar.api_bazar.security.JwtService;
import com.bazar.api_bazar.support.AbstractMySqlTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifica que solo los endpoints de salud de Actuator estén expuestos sin token
 * y el resto quede bloqueado por denegar por defecto.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Actuator health y endurecimiento de observabilidad")
class ObservabilidadIT extends AbstractMySqlTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Test
    @DisplayName("Health, liveness y readiness responden 200 UP sin detalles internos ni token")
    void healthYSondas_respondenUpSinToken() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());

        mockMvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @DisplayName("Otros endpoints de Actuator (/env, /beans) siguen bloqueados incluso con JWT ADMIN")
    void endpointsSensiblesActuator_bloqueados() throws Exception {
        String adminBearer = "Bearer " + jwtService.generarToken("admin", Rol.ADMIN);

        mockMvc.perform(get("/actuator/env"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/env").header("Authorization", adminBearer))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/actuator/beans"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/beans").header("Authorization", adminBearer))
                .andExpect(status().isForbidden());
    }
}
