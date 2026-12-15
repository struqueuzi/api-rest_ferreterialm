package com.ferreterialosmaestros.api_rest.service;

import com.ferreterialosmaestros.api_rest.model.Categoria;
import com.ferreterialosmaestros.api_rest.model.Producto;
import com.ferreterialosmaestros.api_rest.repository.CategoriaRepository;
import com.ferreterialosmaestros.api_rest.repository.ProductoRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductoServiceTest {

    @Mock ProductoRepository repository;
    @Mock CategoriaRepository categorias;
    ProductoService servicio;

    @BeforeEach
    void preparar() {
        servicio = new ProductoService(repository, categorias);
        lenient().when(repository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private Producto producto(String nombre, int precio) {
        var p = new Producto();
        p.setNombre(nombre);
        p.setPrecio(precio);
        p.setStock(10);
        p.setCategoria("Gasfiteria");
        return p;
    }

    @Test
    void alCrearIgnoraElIdQueMandeElClienteYRegistraLaCategoria() {
        var nuevo = producto("Llave Stillson 14", 12990);
        nuevo.setId(55L);

        servicio.guardar(nuevo);

        assertNull(nuevo.getId()); // el id lo genera la base de datos
        verify(categorias).save(any(Categoria.class));
        verify(repository).save(nuevo);
    }

    @Test
    void alActualizarCopiaPrecioStockYDescuento() {
        var existente = producto("Martillo", 8990);
        existente.setId(3L);
        when(repository.bloquearPorId(3L)).thenReturn(Optional.of(existente));

        var cambios = producto("Martillo 16oz", 9990);
        cambios.setStock(4);
        cambios.setDescuento(20);
        cambios.setEsNuevo(true);
        var resultado = servicio.actualizar(3L, cambios);

        assertEquals("Martillo 16oz", resultado.getNombre());
        assertEquals(9990, resultado.getPrecio());
        assertEquals(4, resultado.getStock());
        assertEquals(20, resultado.getDescuento());
        assertTrue(resultado.getEsNuevo());
    }

    @Test
    void actualizarOEliminarUnProductoQueNoExisteDa404() {
        when(repository.bloquearPorId(99L)).thenReturn(Optional.empty());

        var e1 = assertThrows(ResponseStatusException.class, () -> servicio.actualizar(99L, producto("X", 1000)));
        var e2 = assertThrows(ResponseStatusException.class, () -> servicio.eliminar(99L));
        assertEquals(404, e1.getStatusCode().value());
        assertEquals(404, e2.getStatusCode().value());
        verify(repository, never()).delete(any());
    }

    @Test
    void buscarPorIdInexistenteDa404() {
        when(repository.findById(7L)).thenReturn(Optional.empty());
        var e = assertThrows(ResponseStatusException.class, () -> servicio.buscarPorId(7L));
        assertEquals(404, e.getStatusCode().value());
    }

    @Test
    void actualizarStockCambiaSoloElStock() {
        var existente = producto("Martillo", 8990);
        existente.setId(3L);
        existente.setDescuento(15);
        when(repository.bloquearPorId(3L)).thenReturn(Optional.of(existente));

        var resultado = servicio.actualizarStock(3L, 25);

        assertEquals(25, resultado.getStock());
        assertEquals("Martillo", resultado.getNombre()); // lo demás queda igual
        assertEquals(8990, resultado.getPrecio());
        assertEquals(15, resultado.getDescuento());
    }

    @Test
    void stockNegativoONoEncontradoDaError() {
        var e1 = assertThrows(ResponseStatusException.class, () -> servicio.actualizarStock(3L, -1));
        assertEquals(400, e1.getStatusCode().value());

        when(repository.bloquearPorId(99L)).thenReturn(Optional.empty());
        var e2 = assertThrows(ResponseStatusException.class, () -> servicio.actualizarStock(99L, 5));
        assertEquals(404, e2.getStatusCode().value());
        verify(repository, never()).save(any());
    }
}
