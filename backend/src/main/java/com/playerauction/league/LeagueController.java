package com.playerauction.league;

import com.playerauction.account.Account;
import com.playerauction.league.Requests.About;
import com.playerauction.league.Requests.AuctionSetup;
import com.playerauction.league.Requests.LeagueDetails;
import com.playerauction.league.Requests.Outcome;
import com.playerauction.league.Requests.PlayerDetails;
import com.playerauction.league.Requests.TeamDetails;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/leagues")
class LeagueController {

  private final LeagueService leagues;

  LeagueController(LeagueService leagues) {
    this.leagues = leagues;
  }

  @GetMapping
  List<League.Summary> list(@AuthenticationPrincipal Account me) {
    return leagues.list(me.id());
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  League create(@AuthenticationPrincipal Account me, @Valid @RequestBody LeagueDetails body) {
    return leagues.create(me.id(), body);
  }

  /** Answers 204 when the version the browser has is still the latest. */
  @GetMapping("/{id}")
  ResponseEntity<League> show(@AuthenticationPrincipal Account me, @PathVariable UUID id, @RequestParam(required = false) Integer version) {
    return leagues.newer(me.id(), id, version).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
  }

  @PutMapping("/{id}")
  League update(@AuthenticationPrincipal Account me, @PathVariable UUID id, @Valid @RequestBody LeagueDetails body) {
    return leagues.update(me.id(), id, body);
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void delete(@AuthenticationPrincipal Account me, @PathVariable UUID id) {
    leagues.delete(me.id(), id);
  }

  @PutMapping("/{id}/setup")
  League setUp(@AuthenticationPrincipal Account me, @PathVariable UUID id, @Valid @RequestBody AuctionSetup body) {
    return leagues.setUp(me.id(), id, body);
  }

  @PostMapping("/{id}/players")
  League addPlayer(@AuthenticationPrincipal Account me, @PathVariable UUID id, @Valid @RequestBody PlayerDetails body) {
    return leagues.addPlayer(me.id(), id, body);
  }

  @PutMapping("/{id}/players/{player}")
  League updatePlayer(@AuthenticationPrincipal Account me, @PathVariable UUID id, @PathVariable UUID player, @Valid @RequestBody PlayerDetails body) {
    return leagues.updatePlayer(me.id(), id, player, body);
  }

  @DeleteMapping("/{id}/players/{player}")
  League deletePlayer(@AuthenticationPrincipal Account me, @PathVariable UUID id, @PathVariable UUID player) {
    return leagues.deletePlayer(me.id(), id, player);
  }

  @PostMapping("/{id}/teams")
  League addTeam(@AuthenticationPrincipal Account me, @PathVariable UUID id, @Valid @RequestBody TeamDetails body) {
    return leagues.addTeam(me.id(), id, body);
  }

  @PutMapping("/{id}/teams/{team}")
  League updateTeam(@AuthenticationPrincipal Account me, @PathVariable UUID id, @PathVariable UUID team, @Valid @RequestBody TeamDetails body) {
    return leagues.updateTeam(me.id(), id, team, body);
  }

  @DeleteMapping("/{id}/teams/{team}")
  League deleteTeam(@AuthenticationPrincipal Account me, @PathVariable UUID id, @PathVariable UUID team) {
    return leagues.deleteTeam(me.id(), id, team);
  }

  @PostMapping("/{id}/auction/spin")
  League spin(@AuthenticationPrincipal Account me, @PathVariable UUID id) {
    return leagues.spin(me.id(), id);
  }

  @PostMapping("/{id}/auction/open")
  League openBidding(@AuthenticationPrincipal Account me, @PathVariable UUID id, @RequestBody About body) {
    return leagues.openBidding(me.id(), id, body.player());
  }

  @PostMapping("/{id}/auction/result")
  League finish(@AuthenticationPrincipal Account me, @PathVariable UUID id, @RequestBody Outcome body) {
    return leagues.finish(me.id(), id, body);
  }

  @PostMapping("/{id}/auction/undo")
  League undo(@AuthenticationPrincipal Account me, @PathVariable UUID id, @RequestBody About body) {
    return leagues.undo(me.id(), id, body.player());
  }

  @PostMapping("/{id}/auction/again")
  League auctionUnsoldAgain(@AuthenticationPrincipal Account me, @PathVariable UUID id) {
    return leagues.auctionUnsoldAgain(me.id(), id);
  }
}
