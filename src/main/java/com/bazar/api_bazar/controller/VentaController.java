package com.bazar.api_bazar.controller;

import com.bazar.api_bazar.dto.request.VentaRequest;
import com.bazar.api_bazar.dto.response.DetalleVentaResponse;
import com.bazar.api_bazar.dto.response.MayorVentaResponse;
import com.bazar.api_bazar.dto.response.VentaResponse;
import com.bazar.api_bazar.dto.response.VentasDiaResponse;
import com.bazar.api_bazar.service.IVentaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/ventas")
@RequiredArgsConstructor
@Tag(name = "Ventas", description = "Registro de ventas, detalle y reportes")
public class VentaController {

    private final IVentaService ventaService;

    @PostMapping
    @Operation(summary = "Registrar venta descontando stock")
    @ApiResponse(responseCode = "404", description = "Cliente o producto no encontrado",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Stock insuficiente o conflicto de concurrencia",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<VentaResponse> crear(@Valid @RequestBody VentaRequest request) {
        VentaResponse creada = ventaService.crear(request);
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(creada.codigoVenta()).toUri();
        return ResponseEntity.created(ubicacion).body(creada);
    }

    @GetMapping
    @Operation(summary = "Listar ventas paginadas")
    public Page<VentaResponse> listar(@ParameterObject Pageable pageable) {
        return ventaService.listar(pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener venta por ID")
    @ApiResponse(responseCode = "404", description = "Venta no encontrada",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    public VentaResponse obtener(@PathVariable Long id) {
        return ventaService.obtener(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar venta existente reajustando el stock")
    @ApiResponse(responseCode = "404", description = "Venta, cliente o producto no encontrado",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Stock insuficiente o conflicto de concurrencia",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    public VentaResponse actualizar(@PathVariable Long id, @Valid @RequestBody VentaRequest request) {
        return ventaService.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Anular venta y restituir stock (solo ADMIN)")
    @ApiResponse(responseCode = "404", description = "Venta no encontrada",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        ventaService.eliminar(id);
        return ResponseEntity.noContent().build();
    }

    /** Requerimiento 5: productos de una venta. */
    @GetMapping("/{id}/productos")
    @Operation(summary = "Listar productos incluidos en una venta")
    @ApiResponse(responseCode = "404", description = "Venta no encontrada",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    public List<DetalleVentaResponse> listarProductos(@PathVariable Long id) {
        return ventaService.listarProductos(id);
    }

    /** Requerimiento 6: monto total y cantidad de ventas de un día (fecha ISO: yyyy-MM-dd). */
    @GetMapping("/reportes/dia/{fecha}")
    @Operation(summary = "Consultar monto total y cantidad de ventas de un día (solo ADMIN)")
    public VentasDiaResponse totalesPorDia(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return ventaService.totalesPorDia(fecha);
    }

    /** Requerimiento 7: venta de mayor monto. */
    @GetMapping("/reportes/mayor")
    @Operation(summary = "Consultar la venta de mayor monto (solo ADMIN)")
    @ApiResponse(responseCode = "404", description = "No hay ventas registradas",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    public MayorVentaResponse mayorVenta() {
        return ventaService.mayorVenta();
    }
}
