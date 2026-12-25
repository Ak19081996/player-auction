package com.playerauction.common;

import org.springframework.http.HttpStatus;

/** An error whose message is safe and useful to show to the person. */
public class Problem extends RuntimeException {

  private final HttpStatus status;

  public Problem(HttpStatus status, String message) {
    super(message);
    this.status = status;
  }

  public HttpStatus status() {
    return status;
  }

  public static Problem badRequest(String message) {
    return new Problem(HttpStatus.BAD_REQUEST, message);
  }

  public static Problem notFound(String message) {
    return new Problem(HttpStatus.NOT_FOUND, message);
  }

  public static Problem conflict(String message) {
    return new Problem(HttpStatus.CONFLICT, message);
  }
}
