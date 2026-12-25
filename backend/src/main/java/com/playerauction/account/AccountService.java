package com.playerauction.account;

import com.playerauction.common.Problem;
import java.time.Duration;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
class AccountService {

  private record Login(UUID id, String email, String passwordHash) {}

  private final JdbcClient db;
  private final PasswordEncoder passwords;
  private final String decoyHash;
  private final AttemptLimiter perVisitor = new AttemptLimiter(10, Duration.ofMinutes(15));
  private final AttemptLimiter perEmail = new AttemptLimiter(50, Duration.ofMinutes(15));
  private final AttemptLimiter signups = new AttemptLimiter(10, Duration.ofHours(1));

  AccountService(JdbcClient db, PasswordEncoder passwords) {
    this.db = db;
    this.passwords = passwords;
    this.decoyHash = passwords.encode("not a real password");
  }

  Account signUp(String email, String password, String visitor) {
    signups.check(visitor);
    signups.add(visitor);
    return db.sql("insert into users (email, password_hash) values (?, ?) on conflict (lower(email)) do nothing returning id, email")
        .params(email, passwords.encode(password))
        .query(Account.class).optional()
        .orElseThrow(() -> Problem.conflict("There is already an account with this email. Sign in instead."));
  }

  Account signIn(String email, String password, String visitor) {
    String name = email.toLowerCase(Locale.ROOT);
    String key = visitor + " " + name;
    perVisitor.check(key);
    perEmail.check(name);
    Login login = db.sql("select id, email, password_hash from users where lower(email) = ?").param(name)
        .query(Login.class).optional().orElse(null);
    // Always do the slow comparison, so timing does not reveal which emails exist.
    boolean ok = passwords.matches(password, login == null ? decoyHash : login.passwordHash);
    if (login == null || !ok) {
      perVisitor.add(key);
      perEmail.add(name);
      throw new Problem(HttpStatus.UNAUTHORIZED, "That email and password do not match.");
    }
    perVisitor.clear(key);
    return new Account(login.id, login.email);
  }
}
