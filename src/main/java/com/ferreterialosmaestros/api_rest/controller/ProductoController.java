package com.ferreterialosmaestros.api_rest.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.ferreterialosmaestros.api_rest.model.Producto;
import com.ferreterialosmaestros.api_rest.service.ProductoService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import jakarta.validation.Valid;

@RestController
@Tag(name = "Productos")
@RequestMapping("/api/v1/productos")
public class ProductoController {

    private final ProductoService service;

    public ProductoController(ProductoService service) {
        this.service = service;
    }

    @Operation(summary = "Lista el catálogo", description = "Público. Devuelve todos los productos con precio, stock, categoría, descuento y etiqueta nuevo.")
    @GetMapping
    public List<Producto> listar() {
        return service.listar();
    }

    @Operation(summary = "Detalle de un producto", description = "Público. 404 si el producto no existe.")
    @GetMapping("/{id}")
    public Producto buscarPorId(@PathVariable Long id) {
        return service.buscarPorId(id);
    }

    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "jwt")
    @Operation(summary = "Crea un producto", description = "Solo ADMIN. Valida nombre (3-200), precio (1 o más), stock (0 o más) y descuento (0-90). Responde 201.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Producto guardar(@Valid @RequestBody Producto producto) {
        return service.guardar(producto);
    }

    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "jwt")
    @Operation(summary = "Actualiza un producto", description = "Solo ADMIN. Cambia precio, stock, imagen, categoría, descuento y etiqueta nuevo. 404 si no existe.")
    @PutMapping("/{id}")
    public Producto actualizar(
            @PathVariable Long id,
            @Valid @RequestBody Producto producto) {
        return service.actualizar(id, producto);
    }

    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "jwt")
    @Operation(summary = "Elimina un producto", description = "Solo ADMIN. Responde 204. Las órdenes antiguas guardan el nombre y precio del producto.")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        service.eliminar(id);
    }
}