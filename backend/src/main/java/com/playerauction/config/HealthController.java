package com.playerauction.config;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Render's health check. It leaves the database alone, so Neon can sleep when nobody is using the site. */
@RestController
class HealthController {

  @GetMapping("/healthz")
  String health() {
    return "ok";
  }
}
