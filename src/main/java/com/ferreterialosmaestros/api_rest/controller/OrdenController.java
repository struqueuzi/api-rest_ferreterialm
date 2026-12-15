package com.ferreterialosmaestros.api_rest.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.ferreterialosmaestros.api_rest.service.OrdenService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Órdenes")
@RequestMapping("/api/v1/ordenes")
@SecurityRequirement(name="jwt")
public class OrdenController {
    private final OrdenService servicio;
    public OrdenController(OrdenService servicio) { this.servicio = servicio; }
    public record Pago(@jakarta.validation.constraints.NotNull Boolean aprobar) {}
    public record Estado(@NotBlank String estado) {}

    @Operation(summary = "El cliente confirma su carrito", description = "Solo CLIENTE. Revisa stock, aplica descuentos, controla el cupo de cuenta corriente y descuenta el stock en la misma transacción. formaPago: normal, transferencia o cuenta_corriente.")
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public OrdenService.Resumen crear(@Valid @RequestBody OrdenService.Nueva datos, JwtAuthenticationToken jwt) {
        return servicio.crear(jwt.getName(), datos);
    }
    @Operation(summary = "Lista las órdenes", description = "ADMIN y VENDEDOR ven todas; el CLIENTE solo las suyas (según el correo del JWT).")
    @GetMapping
    public List<OrdenService.Resumen> listar(JwtAuthenticationToken jwt) {
        return servicio.listar(jwt.getName(), cliente(jwt));
    }
    @Operation(summary = "Detalle de una orden", description = "ADMIN y VENDEDOR ven cualquiera; el CLIENTE solo las suyas (si no, 404).")
    @GetMapping("/{id}")
    public OrdenService.Resumen detalle(@PathVariable Long id, JwtAuthenticationToken jwt) {
        return servicio.detalle(id, jwt.getName(), cliente(jwt));
    }
    @Operation(summary = "Cambia el estado de seguimiento", description = "ADMIN y VENDEDOR. Estados: Pendiente, En preparación, Enviado o Entregado.")
    @PatchMapping("/{id}")
    public OrdenService.Resumen actualizar(@PathVariable Long id, @Valid @RequestBody Estado datos) {
        return servicio.actualizar(id, datos.estado());
    }
    @Operation(summary = "Confirma o rechaza una transferencia", description = "Solo ADMIN. Si se rechaza, el stock vuelve al inventario. Una orden ya revisada responde 409.")
    @PatchMapping("/{id}/pago")
    public OrdenService.Resumen resolverPago(@PathVariable Long id, @Valid @RequestBody Pago datos) {
        return servicio.resolverPago(id, datos.aprobar());
    }
    private boolean cliente(JwtAuthenticationToken jwt) {
        return "CLIENTE".equals(jwt.getToken().getClaimAsString("rol"));
    }
}
