package com.playerauction.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class DatabaseConfigTest {

  @Test
  void readsTheAddressNeonGivesOut() {
    var a = DatabaseConfig.parse("postgresql://owner:p%40ss+w@ep-x-1.ap-southeast-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require");
    assertEquals("jdbc:postgresql://ep-x-1.ap-southeast-1.aws.neon.tech/neondb?sslmode=require&channelBinding=require", a.jdbcUrl());
    assertEquals("owner", a.user());
    assertEquals("p@ss+w", a.password());
  }

  @Test
  void readsALocalAddress() {
    var a = DatabaseConfig.parse("postgres://postgres@localhost:5432/app");
    assertEquals("jdbc:postgresql://localhost:5432/app", a.jdbcUrl());
    assertEquals("", a.password());
  }

  @Test
  void explainsAWrongAddress() {
    assertThrows(IllegalStateException.class, () -> DatabaseConfig.parse("jdbc:postgresql://localhost/app"));
  }
}
