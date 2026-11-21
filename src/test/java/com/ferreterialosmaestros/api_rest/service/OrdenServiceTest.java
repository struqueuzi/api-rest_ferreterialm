package com.ferreterialosmaestros.api_rest.service;

import com.ferreterialosmaestros.api_rest.model.*;
import com.ferreterialosmaestros.api_rest.repository.*;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// Pruebas unitarias de la logica de compra. Los repositorios son mocks,
// asi se prueba solo la regla de negocio sin levantar la base de datos.
@ExtendWith(MockitoExtension.class)
class OrdenServiceTest {

    @Mock OrdenRepository ordenes;
    @Mock ProductoRepository productos;
    @Mock UsuarioRepository usuarios;
    @Mock ConfiguracionRepository configuracion;

    OrdenService servicio;
    Usuario cliente;
    Producto martillo;

    @BeforeEach
    void preparar() {
        servicio = new OrdenService(ordenes, productos, usuarios, configuracion);

        cliente = new Usuario();
        cliente.id = 3L;
        cliente.correo = "cliente@maestros.cl";
        cliente.rol = Usuario.Rol.CLIENTE;
        cliente.cuentaCorriente = true;
        cliente.cupoCuentaCorriente = 40000;
        cliente.saldoPendiente = 15000;

        martillo = new Producto();
        martillo.setId(3L);
        martillo.setNombre("Martillo de Carpintero 16oz");
        martillo.setPrecio(8990);
        martillo.setStock(14);
        martillo.setDescuento(15);

        lenient().when(usuarios.bloquearPorCorreo("cliente@maestros.cl")).thenReturn(Optional.of(cliente));
        lenient().when(productos.bloquearPorId(3L)).thenReturn(Optional.of(martillo));
        lenient().when(ordenes.save(any(Orden.class))).thenAnswer(inv -> {
            Orden o = inv.getArgument(0);
            o.id = 1001L;
            return o;
        });
    }

    private OrdenService.Nueva pedido(int cantidad, String formaPago) {
        return new OrdenService.Nueva(List.of(new OrdenService.Linea(3L, cantidad)), "retiro", "", formaPago);
    }

    private HttpStatus estadoDe(ResponseStatusException e) {
        return HttpStatus.valueOf(e.getStatusCode().value());
    }

    @Test
    void compraNormalAplicaElDescuentoYDescuentaElStock() {
        var orden = servicio.crear("cliente@maestros.cl", pedido(2, "normal"));

        // 8.990 con 15% = 7.641,5 -> se redondea a la decena: 7.640
        assertEquals(7640, orden.items().get(0).precioUnitario());
        assertEquals(2 * 7640, orden.total());
        assertEquals(12, martillo.getStock());
        assertEquals("Pendiente", orden.estado());
        assertNull(orden.estadoPago());
    }

    @Test
    void sinStockSuficienteNoGuardaLaOrdenNiTocaElStock() {
        var e = assertThrows(ResponseStatusException.class, () -> servicio.crear("cliente@maestros.cl", pedido(20, "normal")));

        assertEquals(HttpStatus.CONFLICT, estadoDe(e));
        assertEquals(14, martillo.getStock());
        verify(ordenes, never()).save(any());
    }

    @Test
    void noAceptaElMismoProductoDosVecesEnLaOrden() {
        var datos = new OrdenService.Nueva(List.of(new OrdenService.Linea(3L, 1), new OrdenService.Linea(3L, 2)), "retiro", "", "normal");
        var e = assertThrows(ResponseStatusException.class, () -> servicio.crear("cliente@maestros.cl", datos));
        assertEquals(HttpStatus.BAD_REQUEST, estadoDe(e));
    }

    @Test
    void despachoSinDireccionEsRechazado() {
        var datos = new OrdenService.Nueva(List.of(new OrdenService.Linea(3L, 1)), "despacho", "  ", "normal");
        var e = assertThrows(ResponseStatusException.class, () -> servicio.crear("cliente@maestros.cl", datos));
        assertEquals(HttpStatus.BAD_REQUEST, estadoDe(e));
    }

    @Test
    void productoQueNoExisteDa404() {
        when(productos.bloquearPorId(99L)).thenReturn(Optional.empty());
        var datos = new OrdenService.Nueva(List.of(new OrdenService.Linea(99L, 1)), "retiro", "", "normal");
        var e = assertThrows(ResponseStatusException.class, () -> servicio.crear("cliente@maestros.cl", datos));
        assertEquals(HttpStatus.NOT_FOUND, estadoDe(e));
    }

    @Test
    void conCuentaCorrienteSubeElSaldoYQuedaElMovimiento() {
        servicio.crear("cliente@maestros.cl", pedido(1, "cuenta_corriente"));

        assertEquals(15000 + 7640, cliente.saldoPendiente);
        var ultimo = cliente.movimientosCC.get(cliente.movimientosCC.size() - 1);
        assertEquals("compra", ultimo.tipo());
        assertEquals(7640, ultimo.monto());
    }

    @Test
    void noDejaComprarSiSuperaElCupoDisponible() {
        cliente.saldoPendiente = 39000; // le quedan $1.000 de cupo
        var e = assertThrows(ResponseStatusException.class, () -> servicio.crear("cliente@maestros.cl", pedido(1, "cuenta_corriente")));

        assertEquals(HttpStatus.CONFLICT, estadoDe(e));
        assertEquals(39000, cliente.saldoPendiente);
    }

    @Test
    void sinCuentaCorrienteHabilitadaNoPuedePagarConElla() {
        cliente.cuentaCorriente = false;
        assertThrows(ResponseStatusException.class, () -> servicio.crear("cliente@maestros.cl", pedido(1, "cuenta_corriente")));
    }

    @Test
    void conTransferenciaQuedaPorConfirmarYGuardaLaCuentaInformada() {
        var cuenta = new CuentaBancaria("BancoEstado", "Cuenta Corriente", "29870014563", "Ferreteria Los Maestros", "76.418.293-6", "pagos@losmaestros.cl");
        when(configuracion.findById(1L)).thenReturn(Optional.of(new ConfiguracionTienda(cuenta)));

        var orden = servicio.crear("cliente@maestros.cl", pedido(1, "transferencia"));

        assertEquals("Por confirmar", orden.estadoPago());
        assertEquals("29870014563", orden.datosTransferencia().numeroCuenta());
    }

    @Test
    void transferenciaSinCuentaConfiguradaEsRechazada() {
        when(configuracion.findById(1L)).thenReturn(Optional.empty());
        var e = assertThrows(ResponseStatusException.class, () -> servicio.crear("cliente@maestros.cl", pedido(1, "transferencia")));
        assertEquals(HttpStatus.CONFLICT, estadoDe(e));
    }

    private Orden ordenConTransferencia() {
        var orden = new Orden();
        orden.id = 1001L;
        orden.cliente = cliente;
        orden.formaPago = "transferencia";
        orden.estadoPago = "Por confirmar";
        orden.items.add(new Orden.Detalle(3L, "Martillo de Carpintero 16oz", 2, 7640));
        orden.total = 15280;
        return orden;
    }

    @Test
    void rechazarLaTransferenciaDevuelveElStockYNoSePuedeRevisarDosVeces() {
        martillo.setStock(12);
        when(ordenes.bloquearPorId(1001L)).thenReturn(Optional.of(ordenConTransferencia()));

        var resultado = servicio.resolverPago(1001L, false);
        assertEquals("Rechazado", resultado.estadoPago());
        assertEquals(14, martillo.getStock());

        var e = assertThrows(ResponseStatusException.class, () -> servicio.resolverPago(1001L, true));
        assertEquals(HttpStatus.CONFLICT, estadoDe(e));
    }

    @Test
    void confirmarLaTransferenciaNoCambiaElStock() {
        martillo.setStock(12);
        when(ordenes.bloquearPorId(1001L)).thenReturn(Optional.of(ordenConTransferencia()));

        assertEquals("Confirmado", servicio.resolverPago(1001L, true).estadoPago());
        assertEquals(12, martillo.getStock());
    }

    @Test
    void unClienteNoPuedeVerLaOrdenDeOtro() {
        when(ordenes.findById(1001L)).thenReturn(Optional.of(ordenConTransferencia()));

        var e = assertThrows(ResponseStatusException.class, () -> servicio.detalle(1001L, "otro@correo.cl", true));
        assertEquals(HttpStatus.NOT_FOUND, estadoDe(e));
        // El vendedor o el admin si la pueden ver
        assertEquals(1001L, servicio.detalle(1001L, "vendedor@maestros.cl", false).id());
    }

    @Test
    void elClienteSoloListaSusOrdenesYElAdminTodas() {
        when(ordenes.findByClienteCorreoOrderByIdDesc("cliente@maestros.cl")).thenReturn(List.of());
        when(ordenes.findAllByOrderByIdDesc()).thenReturn(List.of());

        servicio.listar("cliente@maestros.cl", true);
        verify(ordenes).findByClienteCorreoOrderByIdDesc("cliente@maestros.cl");
        verify(ordenes, never()).findAllByOrderByIdDesc();

        servicio.listar("admin@maestros.cl", false);
        verify(ordenes).findAllByOrderByIdDesc();
    }

    @Test
    void soloAceptaLosEstadosDeSeguimientoValidos() {
        when(ordenes.findById(1001L)).thenReturn(Optional.of(ordenConTransferencia()));

        assertEquals("Enviado", servicio.actualizar(1001L, "Enviado").estado());
        var e = assertThrows(ResponseStatusException.class, () -> servicio.actualizar(1001L, "Perdido"));
        assertEquals(HttpStatus.BAD_REQUEST, estadoDe(e));
    }
}
