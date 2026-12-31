package com.code2job.code2job.web;

import com.code2job.code2job.ai.AiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.Map;

/** Turns every API failure into {"message": "..."} that the page can show as it is. */
@RestControllerAdvice(annotations = RestController.class)
public class ApiErrors {

    private static final Logger log = LoggerFactory.getLogger(ApiErrors.class);

    @ExceptionHandler
    ResponseEntity<Map<String, String>> ai(AiException e) {
        return message(e.status(), e.getMessage());
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> badInput(IllegalArgumentException e) {
        return message(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage());
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> invalid(MethodArgumentNotValidException e) {
        return message(HttpStatus.BAD_REQUEST, e.getFieldErrors().isEmpty()
                ? "Some information is missing."
                : e.getFieldErrors().getFirst().getDefaultMessage());
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> unreadable(HttpMessageNotReadableException e) {
        return message(HttpStatus.BAD_REQUEST, "The request could not be read. Reload the page and try again.");
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> tooBig(MaxUploadSizeExceededException e) {
        return message(HttpStatus.CONTENT_TOO_LARGE, "That file is over 5 MB. Upload a smaller one or paste the text.");
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> unexpected(RuntimeException e) {
        log.error("API request failed", e);
        return message(HttpStatus.INTERNAL_SERVER_ERROR, "Something broke on our side. Try again in a moment.");
    }

    private static ResponseEntity<Map<String, String>> message(HttpStatus status, String text) {
        return ResponseEntity.status(status).body(Map.of("message", text));
    }
}
