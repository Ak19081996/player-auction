package com.playerauction.account;

import com.playerauction.common.Problem;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;

/** Counts attempts per key, in memory. Enough while the app runs as a single server. */
class AttemptLimiter {

  private record Count(int attempts, long until) {}

  private final Map<String, Count> counts = new ConcurrentHashMap<>();
  private final int max;
  private final long windowMillis;

  AttemptLimiter(int max, Duration window) {
    this.max = max;
    this.windowMillis = window.toMillis();
  }

  void check(String key) {
    Count c = counts.get(key);
    if (c != null && c.until > System.currentTimeMillis() && c.attempts >= max) {
      throw new Problem(HttpStatus.TOO_MANY_REQUESTS, "Too many attempts. Wait a few minutes, then try again.");
    }
  }

  void add(String key) {
    long now = System.currentTimeMillis();
    if (counts.size() > 10_000) counts.values().removeIf(c -> c.until <= now);
    counts.merge(key, new Count(1, now + windowMillis),
        (old, first) -> old.until <= now ? first : new Count(old.attempts + 1, old.until));
  }

  void clear(String key) {
    counts.remove(key);
  }
}
