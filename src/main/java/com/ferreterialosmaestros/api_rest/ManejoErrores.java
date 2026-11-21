package com.ferreterialosmaestros.api_rest;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;

// Devuelve siempre el motivo del error en el campo "message", para que el frontend
// pueda mostrarlo (por ejemplo "Supera el cupo disponible" o "Stock insuficiente").
@RestControllerAdvice
public class ManejoErrores {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> errorDeNegocio(ResponseStatusException e, HttpServletRequest request) {
        HttpStatus estado = HttpStatus.valueOf(e.getStatusCode().value());
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("timestamp", Instant.now().toString());
        cuerpo.put("status", estado.value());
        cuerpo.put("error", estado.getReasonPhrase());
        cuerpo.put("message", e.getReason() != null ? e.getReason() : estado.getReasonPhrase());
        cuerpo.put("path", request.getRequestURI());
        return ResponseEntity.status(estado).headers(e.getHeaders()).body(cuerpo);
    }
}