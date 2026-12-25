package com.playerauction.account;

import java.io.Serial;
import java.io.Serializable;
import java.security.Principal;
import java.util.UUID;

/** The signed-in person. Stored in the session. */
public record Account(UUID id, String email) implements Principal, Serializable {

  @Serial
  private static final long serialVersionUID = 1L;

  @Override
  public String getName() {
    return id.toString();
  }
}
