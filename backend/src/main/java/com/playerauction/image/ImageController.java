package com.playerauction.image;

import com.playerauction.account.Account;
import com.playerauction.common.Problem;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/images")
class ImageController {

  private static final int MAX_BYTES = 1_000_000; // the browser shrinks photos well below this

  private final ImageRepository images;

  ImageController(ImageRepository images) {
    this.images = images;
  }

  @PostMapping(consumes = "image/*")
  @ResponseStatus(HttpStatus.CREATED)
  Map<String, UUID> upload(@AuthenticationPrincipal Account me, HttpServletRequest request) throws IOException {
    byte[] data = request.getInputStream().readNBytes(MAX_BYTES + 1);
    if (data.length > MAX_BYTES) throw new Problem(HttpStatus.CONTENT_TOO_LARGE, "That picture is too large.");
    return Map.of("id", images.add(me.id(), typeOf(data), data));
  }

  @GetMapping("/{id}")
  ResponseEntity<byte[]> show(@AuthenticationPrincipal Account me, @PathVariable UUID id) {
    ImageRepository.Image image = images.find(id, me.id()).orElseThrow(() -> Problem.notFound("Picture not found."));
    return ResponseEntity.ok()
        .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePrivate().immutable()) // never changes under one id
        .contentType(MediaType.parseMediaType(image.type()))
        .body(image.data());
  }

  /** Trusts the file's own first bytes, not the type the sender claims. */
  private static String typeOf(byte[] data) {
    String start = new String(data, 0, Math.min(12, data.length), StandardCharsets.ISO_8859_1);
    if (start.startsWith("\u00ff\u00d8\u00ff")) return "image/jpeg";
    if (start.startsWith("\u0089PNG\r\n\u001a\n")) return "image/png";
    if (start.startsWith("RIFF") && start.endsWith("WEBP")) return "image/webp";
    throw Problem.badRequest("Upload a JPG, PNG or WebP picture.");
  }
}
