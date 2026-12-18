package com.akira.parqueos.common.exception;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Manejo global de errores con respuestas RFC 9457 (application/problem+json).
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(RecursoNoEncontradoException.class)
    ProblemDetail noEncontrado(RecursoNoEncontradoException ex, HttpServletRequest req) {
        return problema(HttpStatus.NOT_FOUND, "Recurso no encontrado", ex.getMessage(), req);
    }

    @ExceptionHandler(CredencialesInvalidasException.class)
    ProblemDetail credenciales(CredencialesInvalidasException ex, HttpServletRequest req) {
        return problema(HttpStatus.UNAUTHORIZED, "No autenticado", ex.getMessage(), req);
    }

    @ExceptionHandler(ReglaNegocioException.class)
    ProblemDetail reglaNegocio(ReglaNegocioException ex, HttpServletRequest req) {
        ProblemDetail pd = problema(HttpStatus.UNPROCESSABLE_CONTENT, "Regla de negocio", ex.getMessage(), req);
        pd.setProperty("codigo", ex.getCodigo());
        return pd;
    }

    @ExceptionHandler(ConflictoException.class)
    ProblemDetail conflicto(ConflictoException ex, HttpServletRequest req) {
        return problema(HttpStatus.CONFLICT, "Conflicto", ex.getMessage(), req);
    }

    @ExceptionHandler({AccesoDenegadoException.class, AccessDeniedException.class, AuthorizationDeniedException.class})
    ProblemDetail accesoDenegado(RuntimeException ex, HttpServletRequest req) {
        String detalle = ex instanceof AccesoDenegadoException ? ex.getMessage()
                : "No tiene permisos para realizar esta operación";
        return problema(HttpStatus.FORBIDDEN, "Acceso denegado", detalle, req);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail validacion(MethodArgumentNotValidException ex, HttpServletRequest req) {
        Map<String, String> errores = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> errores.putIfAbsent(e.getField(), e.getDefaultMessage()));
        ex.getBindingResult().getGlobalErrors()
                .forEach(e -> errores.putIfAbsent(e.getObjectName(), e.getDefaultMessage()));
        ProblemDetail pd = problema(HttpStatus.BAD_REQUEST, "Datos inválidos",
                "La solicitud contiene datos inválidos", req);
        pd.setProperty("errores", errores);
        return pd;
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    ProblemDetail validacionParametros(HandlerMethodValidationException ex, HttpServletRequest req) {
        return problema(HttpStatus.BAD_REQUEST, "Datos inválidos", "Parámetros inválidos", req);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingRequestHeaderException.class})
    ProblemDetail solicitudInvalida(Exception ex, HttpServletRequest req) {
        log.debug("Solicitud inválida en {}: {}", req.getRequestURI(), ex.getMessage());
        String detalle = ex instanceof MissingRequestHeaderException m
                ? "Falta el encabezado " + m.getHeaderName()
                : "Formato de solicitud inválido";
        return problema(HttpStatus.BAD_REQUEST, "Solicitud inválida", detalle, req);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ProblemDetail concurrencia(ObjectOptimisticLockingFailureException ex, HttpServletRequest req) {
        return problema(HttpStatus.CONFLICT, "Conflicto de concurrencia",
                "El registro fue modificado por otro usuario. Recargue e intente nuevamente", req);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail integridad(DataIntegrityViolationException ex, HttpServletRequest req) {
        log.warn("Violación de integridad: {}", ex.getMostSpecificCause().getMessage());
        return problema(HttpStatus.CONFLICT, "Conflicto de datos",
                "La operación viola una restricción de datos (registro duplicado o relacionado)", req);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ProblemDetail rutaNoEncontrada(NoResourceFoundException ex, HttpServletRequest req) {
        return problema(HttpStatus.NOT_FOUND, "No encontrado", "Ruta no encontrada", req);
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail general(Exception ex, HttpServletRequest req) {
        log.error("Error no controlado en {} {}", req.getMethod(), req.getRequestURI(), ex);
        return problema(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno",
                "Ocurrió un error inesperado. Intente nuevamente", req);
    }

    private ProblemDetail problema(HttpStatus status, String titulo, String detalle, HttpServletRequest req) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detalle);
        pd.setTitle(titulo);
        pd.setInstance(URI.create(req.getRequestURI()));
        return pd;
    }
}
