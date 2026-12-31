package com.code2job.code2job.ai;

import org.springframework.http.HttpStatus;

/** An AI failure with a message that is safe and useful to show to the visitor. */
public class AiException extends RuntimeException {

    private final HttpStatus status;

    public AiException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
