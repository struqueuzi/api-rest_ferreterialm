package com.ferreterialosmaestros.api_rest;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;

// Manejo de errores de toda la API. Cualquier error responde con el mismo formato:
// { timestamp, status, error, message, path } y, si son errores de validación, además "errores"
// con el mensaje de cada campo. El frontend muestra el texto de "message".
@RestControllerAdvice
public class ManejoErrores {

    private static final Logger log = LoggerFactory.getLogger(ManejoErrores.class);

    // Errores de negocio que lanzan los servicios (stock insuficiente, cupo superado, 404, etc.)
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> errorDeNegocio(ResponseStatusException e, HttpServletRequest request) {
        HttpStatus estado = estadoDe(e.getStatusCode().value());
        String motivo = e.getReason() != null ? e.getReason() : estado.getReasonPhrase();
        return respuesta(estado, motivo, request, null, e.getHeaders());
    }

    // @Valid encontró campos malos en el JSON (precio negativo, correo vacío, etc.)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> datosInvalidos(MethodArgumentNotValidException e, HttpServletRequest request) {
        Map<String, String> errores = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors().forEach(f -> errores.putIfAbsent(f.getField(), f.getDefaultMessage()));
        String detalle = errores.isEmpty() ? "Los datos enviados no son válidos"
                : "Revisa los datos: " + String.join("; ", errores.entrySet().stream()
                        .map(x -> x.getKey() + " " + x.getValue()).toList());
        return respuesta(HttpStatus.BAD_REQUEST, detalle, request, errores, null);
    }

    // El cuerpo no es un JSON válido o un campo trae otro tipo (por ejemplo "precio": "hola")
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> jsonIlegible(HttpMessageNotReadableException e, HttpServletRequest request) {
        return respuesta(HttpStatus.BAD_REQUEST, "El JSON enviado no es válido o algún campo tiene un tipo de dato incorrecto", request, null, null);
    }

    // Un parámetro de la URL con formato incorrecto, por ejemplo /productos/abc
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> parametroInvalido(MethodArgumentTypeMismatchException e, HttpServletRequest request) {
        return respuesta(HttpStatus.BAD_REQUEST, "El parámetro '" + e.getName() + "' tiene un formato inválido", request, null, null);
    }

    // La base de datos rechazó el dato por una restricción (un valor repetido o una relación que no existe)
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> conflictoDeDatos(DataIntegrityViolationException e, HttpServletRequest request) {
        log.warn("Restricción de la base de datos en {}: {}", request.getRequestURI(), e.getMostSpecificCause().getMessage());
        return respuesta(HttpStatus.CONFLICT, "El dato no se pudo guardar porque choca con otro registro de la base de datos", request, null, null);
    }

    // Dos operaciones quisieron bloquear la misma fila y una tuvo que esperar demasiado
    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<Map<String, Object>> filaOcupada(PessimisticLockingFailureException e, HttpServletRequest request) {
        return respuesta(HttpStatus.CONFLICT, "Otra operación está usando este dato en este momento. Intenta de nuevo", request, null, null);
    }

    // Cualquier otro error. Si Spring ya sabe qué código corresponde (405 método no permitido,
    // 404 ruta inexistente, etc.) se respeta; si no, es un error inesperado: 500 sin mostrar detalles internos.
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> errorInesperado(Exception e, HttpServletRequest request) {
        if (e instanceof ErrorResponse conocido) {
            HttpStatus estado = estadoDe(conocido.getStatusCode().value());
            String detalle = conocido.getBody().getDetail();
            return respuesta(estado, detalle != null ? detalle : estado.getReasonPhrase(), request, null, conocido.getHeaders());
        }
        log.error("Error inesperado en {} {}", request.getMethod(), request.getRequestURI(), e);
        return respuesta(HttpStatus.INTERNAL_SERVER_ERROR, "Ocurrió un error inesperado en el servidor. Intenta de nuevo en un momento", request, null, null);
    }

    private static HttpStatus estadoDe(int codigo) {
        HttpStatus estado = HttpStatus.resolve(codigo);
        return estado != null ? estado : HttpStatus.INTERNAL_SERVER_ERROR;
    }

    private static ResponseEntity<Map<String, Object>> respuesta(HttpStatus estado, String mensaje, HttpServletRequest request,
                                                                 Map<String, String> errores, HttpHeaders headers) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("timestamp", Instant.now().toString());
        cuerpo.put("status", estado.value());
        cuerpo.put("error", estado.getReasonPhrase());
        cuerpo.put("message", mensaje);
        cuerpo.put("path", request.getRequestURI());
        if (errores != null && !errores.isEmpty()) cuerpo.put("errores", errores);
        var builder = ResponseEntity.status(estado);
        if (headers != null) builder.headers(headers);
        return builder.body(cuerpo);
    }
}
