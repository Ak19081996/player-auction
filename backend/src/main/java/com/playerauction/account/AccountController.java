package com.playerauction.account;

import com.playerauction.common.Problem;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class AccountController {

  record Credentials(
      @NotNull(message = "Enter a valid email address.")
      @Size(max = 200, message = "Enter a valid email address.")
      @Pattern(regexp = "\\s*[^\\s@]+@[^\\s@]+\\.[^\\s@]+\\s*", message = "Enter a valid email address.") String email,
      @NotNull(message = "Enter your password.") @Size(max = 200, message = "Use a shorter password.") String password) {}

  record Session(String email, boolean allowSignup) {}

  private final AccountService accounts;
  private final SecurityContextRepository contexts;
  private final boolean allowSignup;

  AccountController(AccountService accounts, SecurityContextRepository contexts, @Value("${app.allow-signup}") boolean allowSignup) {
    this.accounts = accounts;
    this.contexts = contexts;
    this.allowSignup = allowSignup;
  }

  @GetMapping("/me")
  Session me(@AuthenticationPrincipal Account account) {
    return new Session(account == null ? null : account.email(), allowSignup);
  }

  @PostMapping("/signup")
  Session signUp(@Valid @RequestBody Credentials c, HttpServletRequest req, HttpServletResponse res) {
    if (!allowSignup) throw new Problem(HttpStatus.FORBIDDEN, "New accounts are turned off.");
    if (c.password.length() < 8) throw Problem.badRequest("Use a password of at least 8 characters.");
    if (c.password.getBytes(StandardCharsets.UTF_8).length > 72) throw Problem.badRequest("Use a shorter password."); // BCrypt's limit
    return start(accounts.signUp(c.email.trim(), c.password, visitor(req)), req, res);
  }

  @PostMapping("/login")
  Session signIn(@Valid @RequestBody Credentials c, HttpServletRequest req, HttpServletResponse res) {
    return start(accounts.signIn(c.email.trim(), c.password, visitor(req)), req, res);
  }

  private Session start(Account account, HttpServletRequest req, HttpServletResponse res) {
    if (req.getSession(false) != null) req.changeSessionId(); // an id from before signing in must not carry over
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(account, null, List.of()));
    SecurityContextHolder.setContext(context);
    contexts.saveContext(context, req, res);
    return new Session(account.email(), allowSignup);
  }

  /** Render sits behind Cloudflare, which always sets this header itself. */
  private static String visitor(HttpServletRequest req) {
    String ip = req.getHeader("CF-Connecting-IP");
    return ip != null ? ip : req.getRemoteAddr();
  }
}
