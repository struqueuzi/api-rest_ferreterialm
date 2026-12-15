package com.ferreterialosmaestros.api_rest;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

// Prueba que cada tipo de error se convierta en el JSON que espera el frontend
class ManejoErroresTest {

    private final ManejoErrores manejo = new ManejoErrores();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/ordenes");

    @Test
    void unErrorDeNegocioDevuelveSuCodigoYSuMotivo() {
        var r = manejo.errorDeNegocio(new ResponseStatusException(HttpStatus.CONFLICT, "Stock insuficiente de Martillo"), request);
        assertEquals(409, r.getStatusCode().value());
        assertEquals("Stock insuficiente de Martillo", r.getBody().get("message"));
        assertEquals("/api/v1/ordenes", r.getBody().get("path"));
    }

    @Test
    void unaRestriccionDeLaBaseDevuelve409SinDetallesInternos() {
        var r = manejo.conflictoDeDatos(new DataIntegrityViolationException("Duplicate entry 'x' for key 'UK_correo'"), request);
        assertEquals(409, r.getStatusCode().value());
        assertFalse(r.getBody().get("message").toString().contains("Duplicate"));
    }

    @Test
    void unErrorInesperadoDevuelve500ConMensajeGenerico() {
        var r = manejo.errorInesperado(new NullPointerException("campo nulo"), request);
        assertEquals(500, r.getStatusCode().value());
        assertTrue(r.getBody().get("message").toString().startsWith("Ocurrió un error inesperado"));
        assertFalse(r.getBody().get("message").toString().contains("nulo")); // no se filtra el detalle técnico
    }
}
