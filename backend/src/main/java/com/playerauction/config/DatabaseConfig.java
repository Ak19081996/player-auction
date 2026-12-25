package com.playerauction.config;

import com.zaxxer.hikari.HikariDataSource;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Connects using the address Neon gives out: postgresql://user:password@host/database?options */
@Configuration
class DatabaseConfig {

  record Address(String jdbcUrl, String user, String password) {}

  @Bean
  HikariDataSource dataSource(@Value("${app.database-url}") String databaseUrl) {
    Address address = parse(databaseUrl);
    HikariDataSource pool = new HikariDataSource();
    pool.setJdbcUrl(address.jdbcUrl());
    pool.setUsername(address.user());
    pool.setPassword(address.password());
    pool.setMaximumPoolSize(5);
    // Let go of idle connections, so that Neon can put the database to sleep.
    pool.setMinimumIdle(0);
    pool.setIdleTimeout(60_000);
    pool.setConnectionTimeout(20_000);
    return pool;
  }

  static Address parse(String databaseUrl) {
    URI uri = URI.create(databaseUrl.trim());
    if (uri.getHost() == null || uri.getScheme() == null || !uri.getScheme().startsWith("postgres")) {
      throw new IllegalStateException("DATABASE_URL must look like postgresql://user:password@host/database");
    }
    String[] login = (uri.getRawUserInfo() == null ? "" : uri.getRawUserInfo()).split(":", 2);
    List<String> options = new ArrayList<>();
    for (String option : (uri.getRawQuery() == null ? "" : uri.getRawQuery()).split("&")) {
      // The Java driver spells this one differently.
      if (!option.isEmpty()) options.add(option.replaceFirst("^channel_binding=", "channelBinding="));
    }
    String port = uri.getPort() == -1 ? "" : ":" + uri.getPort();
    String query = options.isEmpty() ? "" : "?" + String.join("&", options);
    return new Address("jdbc:postgresql://" + uri.getHost() + port + uri.getRawPath() + query,
        decode(login[0]), login.length > 1 ? decode(login[1]) : "");
  }

  private static String decode(String s) {
    return URLDecoder.decode(s.replace("+", "%2B"), StandardCharsets.UTF_8);
  }
}
