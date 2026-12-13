package ru.gradebook.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import ru.gradebook.service.VersionConflictException;

import java.util.NoSuchElementException;

@RestControllerAdvice(assignableTypes = GradebookController.class)
public class ApiErrors {
    private static final Logger LOG = LoggerFactory.getLogger(ApiErrors.class);
    record ErrorBody(String message) {}

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ErrorBody> invalid(IllegalArgumentException ex) { return error(HttpStatus.BAD_REQUEST, ex.getMessage()); }

    @ExceptionHandler({HttpMessageNotReadableException.class, ServletRequestBindingException.class,
            MethodArgumentTypeMismatchException.class})
    ResponseEntity<ErrorBody> format() { return error(HttpStatus.BAD_REQUEST, "Проверьте формат введённых данных."); }

    @ExceptionHandler(NoSuchElementException.class)
    ResponseEntity<ErrorBody> missing(NoSuchElementException ex) { return error(HttpStatus.NOT_FOUND, ex.getMessage()); }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ErrorBody> denied(AccessDeniedException ex) { return error(HttpStatus.FORBIDDEN, ex.getMessage()); }

    @ExceptionHandler(VersionConflictException.class)
    ResponseEntity<ErrorBody> conflict(VersionConflictException ex) { return error(HttpStatus.CONFLICT, ex.getMessage()); }

    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    ResponseEntity<ErrorBody> storage(Exception ex) {
        LOG.error("Ошибка работы с базой данных", ex);
        return error(HttpStatus.SERVICE_UNAVAILABLE, "Не удалось выполнить операцию с базой данных. Попробуйте позже.");
    }

    private ResponseEntity<ErrorBody> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new ErrorBody(message));
    }
}
