package com.example.app.auth;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Greške vraća u obliku {"errors": {"polje": "poruka"}} kako bi frontend
 * mogao prikazati poruku uz pogrešno polje. Vrijedi za sve controllere u aplikaciji
 * (auth, user, quiz…), ne samo za ovaj paket.
 */
@RestControllerAdvice(basePackages = "com.example.app")
public class AuthExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> invalid(MethodArgumentNotValidException e) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fe : e.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(fe.getField(), fe.getDefaultMessage());
        }
        return ResponseEntity.badRequest().body(Map.of("errors", errors));
    }

    @ExceptionHandler(FieldErrorsException.class)
    public ResponseEntity<Map<String, Object>> fieldErrors(FieldErrorsException e) {
        return ResponseEntity.status(e.getStatus()).body(Map.of("errors", e.getErrors()));
    }
}
