package com.playerauction.league;

import com.playerauction.league.League.Player;
import com.playerauction.league.League.Result;
import com.playerauction.league.League.Team;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** The rules of the auction. No database here, so they are easy to test. */
final class AuctionRules {

  static final int MAX_MONEY = 2_000_000_000;
  static final int MAX_PLAYERS = 500;
  static final int MAX_TEAMS = 40;

  record Tally(int count, long spent) {}

  private AuctionRules() {}

  /** How many numbers go on the wheel. Until it is set by hand it follows the number registered. */
  static int wheelSize(League l) {
    return l.totalPlayers() == null ? l.players().size() : l.totalPlayers();
  }

  /** Players still to be picked, in registration order. */
  static List<Player> pool(League l) {
    Set<UUID> done = l.results().stream().map(Result::player).collect(Collectors.toSet());
    return l.players().stream().limit(wheelSize(l)).filter(p -> !done.contains(p.id())).toList();
  }

  static Optional<String> setupProblem(League l) {
    if (l.teams().size() < 2) return Optional.of("Add at least two teams.");
    if (wheelSize(l) < 1) return Optional.of("Register at least one player.");
    if (l.purse() < 1) return Optional.of("Enter a purse for each team.");
    if (l.squadSize() < 1) return Optional.of("Enter how many players a team can have.");
    if (wheelSize(l) > l.players().size()) return Optional.of("Register the remaining players first.");
    return Optional.empty();
  }

  static String status(League l) {
    if (l.started()) return pool(l).isEmpty() ? "Auction complete" : "Auction in progress";
    if (l.players().isEmpty()) return "Ready for players";
    return setupProblem(l).isEmpty() ? "Ready for auction" : "Setting up";
  }

  static Tally tally(League l, UUID team) {
    List<Result> bought = l.results().stream().filter(r -> team.equals(r.team())).toList();
    return new Tally(bought.size(), bought.stream().mapToLong(Result::price).sum());
  }

  /** Why this sale is not allowed, if it is not. */
  static Optional<String> saleProblem(League l, Player player, UUID teamId, int price) {
    if (price < player.basePrice()) return Optional.of("The bid must be at least " + money(player.basePrice()) + ".");
    Team team = l.team(teamId).orElse(null);
    if (team == null) return Optional.of("Choose the team that won the bid.");
    Tally tally = tally(l, teamId);
    long left = l.purse() - tally.spent();
    if (tally.count() >= l.squadSize()) return Optional.of(team.name() + " is full.");
    if (price > left) return Optional.of(team.name() + " has only " + money(left) + " left.");
    return Optional.empty();
  }

  /** Indian grouping: ₹1,00,000. */
  static String money(long amount) {
    return "₹" + NumberFormat.getIntegerInstance(Locale.of("en", "IN")).format(amount);
  }
}
