package com.playerauction.league;

import com.playerauction.league.League.Player;
import com.playerauction.league.League.Result;
import com.playerauction.league.League.Stage;
import com.playerauction.league.League.Team;
import com.playerauction.league.Requests.AuctionSetup;
import com.playerauction.league.Requests.LeagueDetails;
import com.playerauction.league.Requests.PlayerDetails;
import com.playerauction.league.Requests.TeamDetails;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class LeagueRepository {

  private final JdbcClient db;

  LeagueRepository(JdbcClient db) {
    this.db = db;
  }

  List<League> all(UUID userId) {
    return db.sql("select * from leagues where user_id = ? order by created_at").param(userId).query(this::read).list()
        .stream().map(this::fill).toList();
  }

  int count(UUID userId) {
    return db.sql("select count(*) from leagues where user_id = ?").param(userId).query(Integer.class).single();
  }

  Optional<Integer> version(UUID id, UUID userId) {
    return db.sql("select version from leagues where id = ? and user_id = ?").params(id, userId).query(Integer.class).optional();
  }

  Optional<League> find(UUID id, UUID userId) {
    return db.sql("select * from leagues where id = ? and user_id = ?").params(id, userId).query(this::read).optional().map(this::fill);
  }

  /** As find, but makes other changes to this league wait until this one is finished. */
  Optional<League> lock(UUID id, UUID userId) {
    return db.sql("select * from leagues where id = ? and user_id = ? for update").params(id, userId).query(this::read).optional().map(this::fill);
  }

  UUID add(UUID userId, LeagueDetails d) {
    return db.sql("""
            insert into leagues (user_id, name, season, format, venue, auction_date, start_date, organiser, phone, logo_id)
            values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) returning id""")
        .params(userId, d.name(), d.season(), d.format(), d.venue(), d.auctionDate(), d.startDate(), d.organiser(), d.phone(), d.logo())
        .query(UUID.class).single();
  }

  void update(UUID id, LeagueDetails d) {
    db.sql("""
            update leagues set name = ?, season = ?, format = ?, venue = ?, auction_date = ?, start_date = ?, organiser = ?, phone = ?, logo_id = ?
            where id = ?""")
        .params(d.name(), d.season(), d.format(), d.venue(), d.auctionDate(), d.startDate(), d.organiser(), d.phone(), d.logo(), id).update();
  }

  void delete(UUID id) {
    db.sql("delete from leagues where id = ?").param(id).update();
  }

  void nextVersion(UUID id) {
    db.sql("update leagues set version = version + 1 where id = ?").param(id).update();
  }

  void setUp(UUID id, AuctionSetup s) {
    db.sql("update leagues set total_players = ?, purse = ?, squad_size = ? where id = ?")
        .params(s.totalPlayers(), s.purse(), s.squadSize(), id).update();
  }

  void moveTo(UUID id, Stage stage, UUID picked) {
    db.sql("update leagues set stage = ?, picked = ? where id = ?").params(stage.name(), picked, id).update();
  }

  void addPlayer(UUID league, PlayerDetails p) {
    db.sql("insert into players (league_id, name, role, age, batting, bowling, base_price, photo_id) values (?, ?, ?, ?, ?, ?, ?, ?)")
        .params(league, p.name(), p.role(), p.age(), p.batting(), p.bowling(), p.basePrice(), p.photo()).update();
  }

  void updatePlayer(UUID id, PlayerDetails p) {
    db.sql("update players set name = ?, role = ?, age = ?, batting = ?, bowling = ?, base_price = ?, photo_id = ? where id = ?")
        .params(p.name(), p.role(), p.age(), p.batting(), p.bowling(), p.basePrice(), p.photo(), id).update();
  }

  void deletePlayer(UUID id) {
    db.sql("delete from players where id = ?").param(id).update();
  }

  void addTeam(UUID league, TeamDetails t) {
    db.sql("insert into teams (league_id, name, color) values (?, ?, ?)").params(league, t.name(), t.color()).update();
  }

  void updateTeam(UUID id, TeamDetails t) {
    db.sql("update teams set name = ?, color = ? where id = ?").params(t.name(), t.color(), id).update();
  }

  void deleteTeam(UUID id) {
    db.sql("delete from teams where id = ?").param(id).update();
  }

  void addResult(UUID league, Result r) {
    db.sql("insert into results (league_id, player_id, team_id, price) values (?, ?, ?, ?)").params(league, r.player(), r.team(), r.price()).update();
  }

  void deleteResult(UUID player) {
    db.sql("delete from results where player_id = ?").param(player).update();
  }

  /** Forgets who went unsold, and puts everyone registered back in play. */
  void reopen(UUID id) {
    db.sql("delete from results where league_id = ? and team_id is null").param(id).update();
    db.sql("update leagues set total_players = null where id = ?").param(id).update();
  }

  private League read(ResultSet row, int n) throws SQLException {
    return new League(row.getObject("id", UUID.class), row.getInt("version"), row.getString("name"), row.getString("season"),
        row.getString("format"), row.getString("venue"), row.getObject("auction_date", LocalDate.class), row.getObject("start_date", LocalDate.class),
        row.getString("organiser"), row.getString("phone"), row.getObject("logo_id", UUID.class), row.getObject("total_players", Integer.class),
        row.getInt("purse"), row.getInt("squad_size"), Stage.valueOf(row.getString("stage")), row.getObject("picked", UUID.class),
        List.of(), List.of(), List.of());
  }

  private League fill(League l) {
    List<Player> players = db.sql("select id, name, role, age, batting, bowling, base_price, photo_id as photo from players where league_id = ? order by seq")
        .param(l.id()).query(Player.class).list();
    List<Team> teams = db.sql("select id, name, color from teams where league_id = ? order by seq").param(l.id()).query(Team.class).list();
    List<Result> results = db.sql("select player_id as player, team_id as team, price from results where league_id = ? order by seq")
        .param(l.id()).query(Result.class).list();
    return new League(l.id(), l.version(), l.name(), l.season(), l.format(), l.venue(), l.auctionDate(), l.startDate(), l.organiser(), l.phone(),
        l.logo(), l.totalPlayers(), l.purse(), l.squadSize(), l.stage(), l.picked(), players, teams, results);
  }
}
