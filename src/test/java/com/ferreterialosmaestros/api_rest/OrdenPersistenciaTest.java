package com.ferreterialosmaestros.api_rest;

import com.ferreterialosmaestros.api_rest.model.Producto;
import com.ferreterialosmaestros.api_rest.model.Usuario;
import com.ferreterialosmaestros.api_rest.repository.OrdenRepository;
import com.ferreterialosmaestros.api_rest.repository.ProductoRepository;
import com.ferreterialosmaestros.api_rest.repository.UsuarioRepository;
import com.ferreterialosmaestros.api_rest.service.OrdenService;
import com.ferreterialosmaestros.api_rest.service.ProductoService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

// Prueba de integracion con la base H2 en memoria (src/test/resources/application.properties):
// levanta Spring completo y comprueba que la orden quede guardada en las tablas boleta y detalle_boleta.
@SpringBootTest
class OrdenPersistenciaTest {

    @Autowired UsuarioRepository usuarios;
    @Autowired ProductoRepository productos;
    @Autowired OrdenRepository ordenes;
    @Autowired OrdenService servicio;
    @Autowired ProductoService productoService;

    @Test
    @Transactional
    void laCompraQuedaGuardadaConSuDetalleYElStockBaja() {
        var u = new Usuario();
        u.correo = "prueba.persistencia@maestros.cl";
        u.nombre = "Cliente de prueba";
        u.rol = Usuario.Rol.CLIENTE;
        u.hash = "x";
        usuarios.save(u);

        var p = new Producto();
        p.setNombre("Cemento Polpaico 25kg");
        p.setPrecio(4890);
        p.setStock(10);
        p.setCategoria("Materiales de construccion");
        productoService.guardar(p); // asi tambien se crea la fila en la tabla categoria

        var resumen = servicio.crear(u.correo,
            new OrdenService.Nueva(List.of(new OrdenService.Linea(p.getId(), 3)), "retiro", "", "normal"));

        var guardada = ordenes.findById(resumen.id()).orElseThrow();
        assertEquals(3 * 4890, guardada.total);
        assertEquals(1, guardada.items.size());
        assertEquals("Cemento Polpaico 25kg", guardada.items.get(0).productoNombre());
        assertEquals(7, productos.findById(p.getId()).orElseThrow().getStock());
        assertEquals(1, ordenes.findByClienteCorreoOrderByIdDesc(u.correo).size());
    }
}
