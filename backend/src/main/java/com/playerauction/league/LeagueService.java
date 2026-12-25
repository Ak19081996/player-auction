package com.playerauction.league;

import static com.playerauction.common.Problem.badRequest;
import static com.playerauction.common.Problem.conflict;
import static com.playerauction.common.Problem.notFound;

import com.playerauction.common.Problem;
import com.playerauction.image.ImageRepository;
import com.playerauction.league.League.Player;
import com.playerauction.league.League.Result;
import com.playerauction.league.League.Stage;
import com.playerauction.league.League.Team;
import com.playerauction.league.Requests.AuctionSetup;
import com.playerauction.league.Requests.LeagueDetails;
import com.playerauction.league.Requests.Outcome;
import com.playerauction.league.Requests.PlayerDetails;
import com.playerauction.league.Requests.TeamDetails;
import java.security.SecureRandom;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Every change locks the league, checks the rules, and answers with the whole league as it now stands. */
@Service
@Transactional
class LeagueService {

  private static final int MAX_LEAGUES = 100;
  private static final String MOVED_ON = "The auction has moved on, perhaps from another device. This page now shows the latest.";

  private final LeagueRepository leagues;
  private final ImageRepository images;
  private final SecureRandom random = new SecureRandom();

  LeagueService(LeagueRepository leagues, ImageRepository images) {
    this.leagues = leagues;
    this.images = images;
  }

  @Transactional(readOnly = true)
  List<League.Summary> list(UUID user) {
    return leagues.all(user).stream().map(l -> new League.Summary(l.id(), l.name(), l.season(), l.format(), l.venue(), l.auctionDate(), l.logo(),
        l.players().size(), l.teams().size(), AuctionRules.status(l))).toList();
  }

  /** Empty when the browser already has this version. Open pages ask every few seconds, so this is the common case. */
  @Transactional(readOnly = true)
  Optional<League> newer(UUID user, UUID id, Integer known) {
    int version = leagues.version(id, user).orElseThrow(LeagueService::noLeague);
    return Objects.equals(known, version) ? Optional.empty() : leagues.find(id, user);
  }

  League create(UUID user, LeagueDetails details) {
    if (leagues.count(user) >= MAX_LEAGUES) throw badRequest("This account has reached its limit for leagues.");
    images.replace(user, null, details.logo());
    return leagues.find(leagues.add(user, details), user).orElseThrow();
  }

  League update(UUID user, UUID id, LeagueDetails details) {
    return change(user, id, l -> {
      images.replace(user, l.logo(), details.logo());
      leagues.update(id, details);
    });
  }

  void delete(UUID user, UUID id) {
    League l = leagues.lock(id, user).orElseThrow(LeagueService::noLeague);
    leagues.delete(id);
    images.delete(Stream.concat(Stream.of(l).map(League::logo), l.players().stream().map(Player::photo)).filter(Objects::nonNull).toList());
  }

  League setUp(UUID user, UUID id, AuctionSetup setup) {
    return change(user, id, l -> {
      for (Team t : l.teams()) {
        AuctionRules.Tally tally = AuctionRules.tally(l, t.id());
        if (setup.purse() < tally.spent()) {
          throw conflict("%s has already spent %s, so the purse cannot be lower than that.".formatted(t.name(), AuctionRules.money(tally.spent())));
        }
        if (setup.squadSize() < tally.count()) {
          throw conflict("%s already has %d players, so the limit cannot be lower than that.".formatted(t.name(), tally.count()));
        }
      }
      leagues.setUp(id, setup);
    });
  }

  League addPlayer(UUID user, UUID id, PlayerDetails details) {
    return change(user, id, l -> {
      if (l.players().size() >= AuctionRules.MAX_PLAYERS) throw badRequest("A league can have up to 500 players.");
      images.replace(user, null, details.photo());
      leagues.addPlayer(id, details);
    });
  }

  League updatePlayer(UUID user, UUID id, UUID player, PlayerDetails details) {
    return change(user, id, l -> {
      images.replace(user, find(l, player).photo(), details.photo());
      leagues.updatePlayer(player, details);
    });
  }

  League deletePlayer(UUID user, UUID id, UUID player) {
    return change(user, id, l -> {
      Player p = find(l, player);
      if (l.started()) throw conflict("Players cannot be removed once the auction has started.");
      if (player.equals(l.picked())) throw conflict(p.name() + " is being auctioned right now.");
      leagues.deletePlayer(player);
      images.replace(user, p.photo(), null);
    });
  }

  League addTeam(UUID user, UUID id, TeamDetails details) {
    return change(user, id, l -> {
      if (l.started()) throw conflict("Teams cannot be added once the auction has started.");
      if (l.teams().size() >= AuctionRules.MAX_TEAMS) throw badRequest("A league can have up to 40 teams.");
      leagues.addTeam(id, details);
    });
  }

  League updateTeam(UUID user, UUID id, UUID team, TeamDetails details) {
    return change(user, id, l -> {
      l.team(team).orElseThrow(() -> notFound("Team not found."));
      leagues.updateTeam(team, details);
    });
  }

  League deleteTeam(UUID user, UUID id, UUID team) {
    return change(user, id, l -> {
      l.team(team).orElseThrow(() -> notFound("Team not found."));
      if (l.started()) throw conflict("Teams cannot be removed once the auction has started.");
      leagues.deleteTeam(team);
    });
  }

  /** Picks a player at random. The browser then turns its wheel to land on that number. */
  League spin(UUID user, UUID id) {
    return change(user, id, l -> {
      if (l.stage() == Stage.PHOTO || l.stage() == Stage.CARD) throw conflict(MOVED_ON);
      AuctionRules.setupProblem(l).ifPresent(problem -> {
        throw conflict(problem);
      });
      List<Player> pool = AuctionRules.pool(l);
      if (pool.isEmpty()) throw conflict("Every player has been through the auction.");
      leagues.moveTo(id, Stage.PHOTO, pool.get(random.nextInt(pool.size())).id());
    });
  }

  League openBidding(UUID user, UUID id, UUID player) {
    return change(user, id, l -> leagues.moveTo(id, Stage.CARD, current(l, Stage.PHOTO, player).id()));
  }

  League finish(UUID user, UUID id, Outcome o) {
    return change(user, id, l -> {
      Player p = current(l, Stage.CARD, o.player());
      if (o.team() != null) {
        AuctionRules.saleProblem(l, p, o.team(), o.price()).ifPresent(problem -> {
          throw conflict(problem);
        });
      }
      leagues.addResult(id, new Result(p.id(), o.team(), o.team() == null ? 0 : o.price()));
      leagues.moveTo(id, Stage.SOLD, p.id());
    });
  }

  League undo(UUID user, UUID id, UUID player) {
    return change(user, id, l -> {
      if (!l.started() || !l.results().getLast().player().equals(player)) throw conflict(MOVED_ON);
      leagues.deleteResult(player);
      leagues.moveTo(id, Stage.CARD, player);
    });
  }

  /** Puts everyone who was not sold back on the wheel. */
  League auctionUnsoldAgain(UUID user, UUID id) {
    return change(user, id, l -> {
      if (l.stage() == Stage.PHOTO || l.stage() == Stage.CARD) throw conflict("Finish the player being auctioned first.");
      leagues.reopen(id);
      leagues.moveTo(id, Stage.WHEEL, null);
    });
  }

  private League change(UUID user, UUID id, Consumer<League> work) {
    work.accept(leagues.lock(id, user).orElseThrow(LeagueService::noLeague));
    leagues.nextVersion(id);
    return leagues.find(id, user).orElseThrow();
  }

  /** The player on screen, as long as the auction is still at that step with that player. */
  private static Player current(League l, Stage stage, UUID player) {
    if (l.stage() != stage || l.picked() == null || !l.picked().equals(player)) throw conflict(MOVED_ON);
    return find(l, player);
  }

  private static Player find(League l, UUID player) {
    return l.player(player).orElseThrow(() -> notFound("Player not found."));
  }

  private static Problem noLeague() {
    return notFound("League not found.");
  }
}
