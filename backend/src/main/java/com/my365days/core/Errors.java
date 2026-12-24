package com.my365days.core;

import java.time.DateTimeException;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

@RestControllerAdvice
public class Errors {
    @ExceptionHandler(ApiException.class)
    ResponseEntity<Map<String, String>> api(ApiException e) {
        return body(e.status, e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, String>> invalid(MethodArgumentNotValidException e) {
        var f = e.getBindingResult().getFieldErrors().stream().findFirst();
        return body(HttpStatus.BAD_REQUEST, f.map(x -> x.getField() + " " + x.getDefaultMessage()).orElse("Invalid request"));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<Map<String, String>> unreadable(Exception e) {
        return body(HttpStatus.BAD_REQUEST, "The request could not be read");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Map<String, String>> integrity(DataIntegrityViolationException e) {
        return body(HttpStatus.CONFLICT, "That conflicts with existing data");
    }

    /** A date or time that parses but cannot be used, such as a year far outside the calendar. */
    @ExceptionHandler(DateTimeException.class)
    ResponseEntity<Map<String, String>> date(DateTimeException e) {
        return body(HttpStatus.BAD_REQUEST, "That date or time is out of range");
    }

    /** A request to an upload address that carries no readable file. */
    @ExceptionHandler(MultipartException.class)
    ResponseEntity<Map<String, String>> upload(MultipartException e) {
        return e instanceof MaxUploadSizeExceededException
                ? body(HttpStatus.PAYLOAD_TOO_LARGE, "The file is too large")
                : body(HttpStatus.BAD_REQUEST, "Attach a file");
    }

    private static ResponseEntity<Map<String, String>> body(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("error", message));
    }
}
