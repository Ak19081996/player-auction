package com.playerauction.common;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Turns every failure into {"error": "a sentence"}. */
@RestControllerAdvice
class ApiExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

  @ExceptionHandler
  ResponseEntity<Map<String, String>> problem(Problem e) {
    return answer(e.status(), e.getMessage());
  }

  @ExceptionHandler
  ResponseEntity<Map<String, String>> invalid(MethodArgumentNotValidException e) {
    return answer(HttpStatus.BAD_REQUEST, e.getBindingResult().getAllErrors().getFirst().getDefaultMessage());
  }

  @ExceptionHandler({HttpMessageNotReadableException.class})
  ResponseEntity<Map<String, String>> unreadable(Exception e) {
    return answer(HttpStatus.BAD_REQUEST, "Some of what was entered could not be read. Check it, then try again.");
  }

  /** An id in the address that is not an id at all. */
  @ExceptionHandler
  ResponseEntity<Map<String, String>> badId(MethodArgumentTypeMismatchException e) {
    return answer(HttpStatus.NOT_FOUND, "Not found.");
  }

  @ExceptionHandler
  ResponseEntity<Map<String, String>> other(Exception e) {
    if (e instanceof ErrorResponse known && known.getStatusCode().is4xxClientError()) {
      return ResponseEntity.status(known.getStatusCode()).body(Map.of("error", "That request could not be handled."));
    }
    log.error("Request failed", e);
    return answer(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong. Try again in a moment.");
  }

  private static ResponseEntity<Map<String, String>> answer(HttpStatus status, String message) {
    return ResponseEntity.status(status).body(Map.of("error", message));
  }
}
