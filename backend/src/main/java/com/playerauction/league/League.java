package com.playerauction.league;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** A league with everything in it, exactly as the browser receives it. */
public record League(
    UUID id, int version, String name, String season, String format, String venue, LocalDate auctionDate, LocalDate startDate,
    String organiser, String phone, UUID logo, Integer totalPlayers, int purse, int squadSize, Stage stage, UUID picked,
    List<Player> players, List<Team> teams, List<Result> results) {

  /** Where the auction is: wheel, then the big photo, then the bidding card, then sold, then the wheel again. */
  public enum Stage { WHEEL, PHOTO, CARD, SOLD }

  public record Player(UUID id, String name, String role, int age, String batting, String bowling, int basePrice, UUID photo) {}

  public record Team(UUID id, String name, String color) {}

  /** One player's outcome. The team is null when nobody bid. */
  public record Result(UUID player, UUID team, int price) {}

  public record Summary(UUID id, String name, String season, String format, String venue, LocalDate auctionDate, UUID logo,
      int players, int teams, String status) {}

  public Optional<Player> player(UUID id) {
    return players.stream().filter(p -> p.id().equals(id)).findFirst();
  }

  public Optional<Team> team(UUID id) {
    return teams.stream().filter(t -> t.id().equals(id)).findFirst();
  }

  public boolean started() {
    return !results.isEmpty();
  }
}
