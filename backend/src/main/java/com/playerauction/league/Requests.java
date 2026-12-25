package com.playerauction.league;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

/** What the browser sends, with the checks that need nothing but the form itself. */
final class Requests {

  private Requests() {}

  private static String clean(String s) {
    return s == null ? "" : s.strip();
  }

  record LeagueDetails(
      @NotBlank(message = "Enter the league’s name.") @Size(max = 80, message = "Use a shorter league name.") String name,
      @NotBlank(message = "Enter the season, such as 2027.") @Size(max = 20, message = "Use a shorter season.") String season,
      @NotNull(message = "Choose a format.") @Pattern(regexp = "T10|T20|40 overs|50 overs|Tennis ball", message = "Choose a format.") String format,
      @Size(max = 80, message = "Use a shorter ground name.") String venue,
      LocalDate auctionDate,
      LocalDate startDate,
      @Size(max = 80, message = "Use a shorter organiser name.") String organiser,
      @Size(max = 30, message = "Use a shorter phone number.") String phone,
      UUID logo) {

    LeagueDetails {
      name = clean(name);
      season = clean(season);
      venue = clean(venue);
      organiser = clean(organiser);
      phone = clean(phone);
    }

    @AssertTrue(message = "The auction date must be before the first match.")
    boolean isInOrder() {
      return auctionDate == null || startDate == null || !auctionDate.isAfter(startDate);
    }
  }

  record PlayerDetails(
      @NotBlank(message = "Enter the player’s name.") @Size(max = 80, message = "Use a shorter player name.") String name,
      @NotNull(message = "Choose a role.") @Pattern(regexp = "Batter|Bowler|All-rounder|Wicketkeeper", message = "Choose a role.") String role,
      @Min(value = 5, message = "Enter the player’s age, between 5 and 99.")
      @Max(value = 99, message = "Enter the player’s age, between 5 and 99.") int age,
      @NotNull(message = "Choose a batting style.") @Pattern(regexp = "(Right|Left)-hand", message = "Choose a batting style.") String batting,
      @NotNull(message = "Choose a bowling style.")
      @Pattern(regexp = "(Right|Left)-arm (pace|spin)|Does not bowl", message = "Choose a bowling style.") String bowling,
      @Min(value = 1, message = "Enter a base price.") @Max(value = AuctionRules.MAX_MONEY, message = "Enter a lower base price.") int basePrice,
      UUID photo) {

    PlayerDetails {
      name = clean(name);
    }
  }

  record TeamDetails(
      @NotBlank(message = "Enter the team’s name.") @Size(max = 60, message = "Use a shorter team name.") String name,
      @NotNull(message = "Choose a team colour.") @Pattern(regexp = "#[0-9a-f]{6}", message = "Choose a team colour.") String color) {

    TeamDetails {
      name = clean(name);
    }
  }

  record AuctionSetup(
      @Min(value = 0, message = "Enter the number of players.")
      @Max(value = AuctionRules.MAX_PLAYERS, message = "The wheel can hold up to 500 players.") Integer totalPlayers,
      @Min(value = 0, message = "Enter a purse for each team.")
      @Max(value = AuctionRules.MAX_MONEY, message = "Enter a smaller purse.") int purse,
      @Min(value = 0, message = "Enter how many players a team can have.")
      @Max(value = AuctionRules.MAX_PLAYERS, message = "A team can have up to 500 players.") int squadSize) {}

  /** Names the player a click was about, so a late click cannot act on the next one. */
  record About(UUID player) {}

  /** The team is null when nobody bid. */
  record Outcome(UUID player, UUID team, int price) {}
}
