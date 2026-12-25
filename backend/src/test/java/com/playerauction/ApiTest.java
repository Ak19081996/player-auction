package com.playerauction;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.playerauction.image.ImageRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Drives the real server over HTTP. Needs an empty Postgres database, named by TEST_DATABASE_URL. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
    properties = "app.database-url=${TEST_DATABASE_URL:postgresql://postgres@localhost:5432/player_auction_test}")
class ApiTest {

  private static final byte[] PNG = Base64.getDecoder().decode(
      "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==");
  private static final AtomicInteger PEOPLE = new AtomicInteger();
  private static final String PASSWORD = "correct horse";

  @Value("${local.server.port}")
  int port;
  @Autowired
  JsonMapper json;
  @Autowired
  ImageRepository images;

  record Answer(int status, byte[] bytes, JsonNode body, Map<String, List<String>> headers) {
    String error() {
      return body.path("error").asString();
    }
  }

  /** One browser: keeps its cookies and sends the CSRF token, as Angular does. */
  class Browser {
    final HttpClient http = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build();
    final Map<String, String> cookies = new HashMap<>();
    final String ip = "10.0.0." + PEOPLE.incrementAndGet();
    String email;

    Answer send(String method, String path, Object body) {
      try {
        boolean raw = body instanceof byte[];
        HttpRequest.Builder r = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).header("CF-Connecting-IP", ip);
        synchronized (cookies) {
          if (!cookies.isEmpty()) r.header("Cookie", String.join("; ", cookies.entrySet().stream().map(c -> c.getKey() + "=" + c.getValue()).toList()));
          if (cookies.containsKey("XSRF-TOKEN")) r.header("X-XSRF-TOKEN", cookies.get("XSRF-TOKEN"));
        }
        if (body != null) r.header("Content-Type", raw ? "image/png" : "application/json");
        r.method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofByteArray(raw ? (byte[]) body : json.writeValueAsBytes(body)));
        HttpResponse<byte[]> res = http.send(r.build(), BodyHandlers.ofByteArray());
        synchronized (cookies) {
          for (String c : res.headers().allValues("set-cookie")) {
            String[] pair = c.split(";", 2)[0].split("=", 2);
            if (pair[1].isEmpty() || c.contains("Max-Age=0")) cookies.remove(pair[0]);
            else cookies.put(pair[0], pair[1]);
          }
        }
        boolean isJson = res.headers().firstValue("content-type").orElse("").contains("json");
        return new Answer(res.statusCode(), res.body(), isJson ? json.readTree(res.body()) : json.nullNode(), res.headers().map());
      } catch (Exception e) {
        throw new AssertionError(e);
      }
    }

    JsonNode ok(String method, String path, Object body) {
      Answer a = send(method, path, body);
      assertTrue(a.status < 300, () -> method + " " + path + " gave " + a.status + ": " + a.body);
      return a.body;
    }

    void refused(int status, String method, String path, Object body) {
      assertEquals(status, send(method, path, body).status, () -> method + " " + path + " " + body);
    }
  }

  Browser visitor() {
    Browser b = new Browser();
    b.ok("GET", "/api/me", null);
    return b;
  }

  Browser person() {
    Browser b = visitor();
    b.email = "person-" + UUID.randomUUID() + "@example.com";
    b.ok("POST", "/api/signup", login(b.email, PASSWORD));
    return b;
  }

  static Map<String, Object> login(String email, String password) {
    return Map.of("email", email, "password", password);
  }

  static Map<String, Object> with(Map<String, Object> base, String key, Object value) {
    Map<String, Object> m = new HashMap<>(base);
    m.put(key, value);
    return m;
  }

  static final Map<String, Object> LEAGUE = Map.of("name", "Test League", "season", "2027", "format", "T20", "auctionDate", "2027-01-17", "startDate", "2027-02-06");
  static final Map<String, Object> PLAYER = Map.of("name", "Asha", "role", "Batter", "age", 24, "batting", "Right-hand", "bowling", "Does not bowl", "basePrice", 5000);

  static Map<String, Object> setup(Integer total, int purse, int squad) {
    return with(Map.of("purse", purse, "squadSize", squad), "totalPlayers", total);
  }

  static Map<String, Object> bid(String player, String team, int price) {
    return with(Map.of("player", player, "price", price), "team", team);
  }

  JsonNode league(Browser me, int players, int teams, Map<String, Object> setup) {
    JsonNode l = me.ok("POST", "/api/leagues", LEAGUE);
    for (int i = 1; i <= players; i++) me.ok("POST", at(l) + "/players", with(PLAYER, "name", "Player " + i));
    for (int i = 1; i <= teams; i++) me.ok("POST", at(l) + "/teams", Map.of("name", "Team " + i, "color", "#1a6fd1"));
    if (setup != null) me.ok("PUT", at(l) + "/setup", setup);
    return me.ok("GET", at(l), null);
  }

  static String at(JsonNode league) {
    return "/api/leagues/" + league.get("id").asString();
  }

  static String id(JsonNode node, String list, int index) {
    return node.get(list).get(index).get("id").asString();
  }

  @Test
  void signUpSignOutSignIn() {
    Browser me = person();
    assertEquals(me.email, me.ok("GET", "/api/me", null).get("email").asString());
    me.refused(409, "POST", "/api/signup", login(me.email.toUpperCase(), "another one"));
    Map<String, String> old = new HashMap<>(me.cookies);
    me.ok("POST", "/api/logout", null);
    me.refused(401, "GET", "/api/leagues", null);
    me.cookies.putAll(old);
    me.refused(401, "GET", "/api/leagues", null); // the old cookie is dead
    me.refused(401, "POST", "/api/login", login(me.email, "wrong wrong"));
    me.refused(401, "POST", "/api/login", login("nobody@example.com", "wrong wrong"));
    me.ok("POST", "/api/login", login(me.email.toUpperCase(), PASSWORD));
    me.ok("GET", "/api/leagues", null);
    visitor().refused(400, "POST", "/api/signup", login("x@example.com", "short"));
    visitor().refused(400, "POST", "/api/signup", login("not an email", PASSWORD));
  }

  @Test
  void signingInChangesTheSessionId() {
    Browser me = person();
    String before = me.cookies.get("SESSION");
    me.ok("POST", "/api/login", login(me.email, PASSWORD));
    assertNotEquals(before, me.cookies.get("SESSION"));
  }

  @Test
  void repeatedWrongPasswordsAreStopped() {
    Browser me = person();
    for (int i = 0; i < 10; i++) me.refused(401, "POST", "/api/login", login(me.email, "wrong wrong"));
    me.refused(429, "POST", "/api/login", login(me.email, PASSWORD));
  }

  @Test
  void requestsWithoutTheCsrfTokenAreRefused() {
    Browser me = person();
    me.cookies.remove("XSRF-TOKEN");
    me.refused(403, "POST", "/api/leagues", LEAGUE);
  }

  @Test
  void accountsCannotReachEachOther() {
    Browser a = person(), b = person();
    JsonNode l = league(a, 2, 2, null);
    String photo = a.ok("POST", "/api/images", PNG).get("id").asString();
    b.refused(404, "GET", at(l), null);
    b.refused(404, "PUT", at(l), LEAGUE);
    b.refused(404, "DELETE", at(l), null);
    b.refused(404, "PUT", at(l) + "/setup", setup(null, 1000, 5));
    b.refused(404, "POST", at(l) + "/players", PLAYER);
    b.refused(404, "DELETE", at(l) + "/players/" + id(l, "players", 0), null);
    b.refused(404, "POST", at(l) + "/auction/spin", null);
    b.refused(404, "GET", "/api/images/" + photo, null);
    b.refused(400, "POST", "/api/leagues", with(LEAGUE, "logo", photo));
    assertEquals(0, b.ok("GET", "/api/leagues", null).size());
    JsonNode own = league(b, 1, 2, null); // nor through a league of its own
    b.refused(404, "DELETE", at(own) + "/players/" + id(l, "players", 0), null);
    b.refused(404, "PUT", at(own) + "/teams/" + id(l, "teams", 0), Map.of("name", "x", "color", "#000000"));
    visitor().refused(401, "GET", at(l), null);
  }

  @Test
  void formsAreChecked() {
    Browser me = person();
    JsonNode l = league(me, 0, 0, null);
    for (var c : List.<Map.Entry<String, Object>>of(Map.entry("name", " "), Map.entry("season", ""), Map.entry("format", "Chess"),
        Map.entry("auctionDate", "2027-02-30"), Map.entry("auctionDate", "2027-03-01"))) {
      me.refused(400, "POST", "/api/leagues", with(LEAGUE, c.getKey(), c.getValue()));
    }
    for (var c : List.<Map.Entry<String, Object>>of(Map.entry("name", ""), Map.entry("age", 0), Map.entry("basePrice", 0), Map.entry("basePrice", 1.5),
        Map.entry("basePrice", 3_000_000_000L), Map.entry("role", "Coach"), Map.entry("photo", "nope"))) {
      me.refused(400, "POST", at(l) + "/players", with(PLAYER, c.getKey(), c.getValue()));
    }
    assertEquals("Enter the league’s name.", me.send("POST", "/api/leagues", with(LEAGUE, "name", "")).error());
    me.refused(400, "POST", at(l) + "/teams", Map.of("name", "x", "color", "red;"));
    me.refused(404, "GET", "/api/leagues/not-an-id", null);
    me.refused(404, "GET", "/api/nothing-here", null);
  }

  @Test
  void photosAreSavedReplacedAndRemoved() {
    Browser me = person();
    JsonNode l = league(me, 2, 0, null);
    String one = me.ok("POST", "/api/images", PNG).get("id").asString(), two = me.ok("POST", "/api/images", PNG).get("id").asString();
    String player = at(l) + "/players/" + id(l, "players", 0);
    me.ok("PUT", player, with(PLAYER, "photo", one));
    Answer got = me.send("GET", "/api/images/" + one, null);
    assertArrayEquals(PNG, got.bytes);
    assertEquals(List.of("image/png"), got.headers.get("content-type"));
    assertTrue(got.headers.get("cache-control").getFirst().contains("private"));
    me.ok("PUT", player, with(PLAYER, "photo", two));
    me.refused(404, "GET", "/api/images/" + one, null);
    me.refused(400, "POST", "/api/images", "<svg onload=\"alert(1)\"></svg>".getBytes(StandardCharsets.UTF_8));
    me.refused(413, "POST", "/api/images", new byte[1_000_001]);
    images.deleteUnused();
    me.ok("GET", "/api/images/" + two, null);
    me.ok("DELETE", at(l), null);
    me.refused(404, "GET", "/api/images/" + two, null);
  }

  @Test
  void theAuctionFollowsItsStepsAndRefusesLateClicks() {
    Browser me = person();
    JsonNode l = league(me, 4, 2, setup(null, 12000, 1));
    String a = id(l, "teams", 0), b = id(l, "teams", 1), auction = at(l) + "/auction";
    JsonNode spun = me.ok("POST", auction + "/spin", null);
    assertEquals("PHOTO", spun.get("stage").asString());
    String player = spun.get("picked").asString();
    me.refused(409, "POST", auction + "/spin", null);
    me.refused(409, "POST", auction + "/result", bid(player, a, 6000)); // the photo comes before the bid
    me.refused(409, "DELETE", at(l) + "/players/" + player, null);
    assertEquals("CARD", me.ok("POST", auction + "/open", Map.of("player", player)).get("stage").asString());
    assertEquals("The bid must be at least ₹5,000.", me.send("POST", auction + "/result", bid(player, a, 4999)).error());
    assertEquals("Team 1 has only ₹12,000 left.", me.send("POST", auction + "/result", bid(player, a, 12001)).error());
    me.refused(409, "POST", auction + "/result", bid(player, player, 6000));
    me.refused(409, "POST", auction + "/result", bid(UUID.randomUUID().toString(), a, 6000));

    List<CompletableFuture<Integer>> clicks = new ArrayList<>(); // two devices at the same moment
    for (int i = 0; i < 2; i++) clicks.add(CompletableFuture.supplyAsync(() -> me.send("POST", auction + "/result", bid(player, a, 6000)).status));
    assertEquals(List.of(200, 409), clicks.stream().map(CompletableFuture::join).sorted().toList());

    l = me.ok("GET", at(l), null);
    assertEquals(1, l.get("results").size());
    assertEquals(204, me.send("GET", at(l) + "?version=" + l.get("version").asInt(), null).status);
    me.refused(409, "PUT", at(l) + "/setup", setup(null, 5999, 1));
    me.refused(409, "POST", at(l) + "/teams", Map.of("name", "Late", "color", "#000000"));
    me.refused(409, "DELETE", at(l) + "/teams/" + b, null);

    assertEquals("CARD", me.ok("POST", auction + "/undo", Map.of("player", player)).get("stage").asString());
    me.refused(409, "POST", auction + "/undo", Map.of("player", player));
    me.ok("POST", auction + "/result", bid(player, a, 6000));
    String next = me.ok("POST", auction + "/spin", null).get("picked").asString();
    assertNotEquals(player, next);
    me.ok("POST", auction + "/open", Map.of("player", next));
    assertEquals("Team 1 is full.", me.send("POST", auction + "/result", bid(next, a, 5000)).error());
  }

  @Test
  void theWheelHoldsOnlyTheNumbersItWasSetTo() {
    Browser me = person();
    JsonNode one = league(me, 3, 2, setup(1, 100000, 3));
    assertEquals(id(one, "players", 0), me.ok("POST", at(one) + "/auction/spin", null).get("picked").asString());
    JsonNode tooMany = league(me, 2, 2, setup(5, 100000, 3));
    me.refused(409, "POST", at(tooMany) + "/auction/spin", null);
  }

  @Test
  void wholeAuctionsAlwaysAddUp() {
    Browser me = person();
    Random random = new Random();
    for (int run = 0; run < 8; run++) {
      int players = 3 + run, purse = 20000 + run * 3000, squad = 2 + run % 4;
      JsonNode l = league(me, players, 2 + run % 3, setup(null, purse, squad));
      String auction = at(l) + "/auction";
      for (int round = 0; round < 2; round++) {
        while (l.get("results").size() < players) {
          String player = me.ok("POST", auction + "/spin", null).get("picked").asString();
          me.ok("POST", auction + "/open", Map.of("player", player));
          String team = id(l, "teams", random.nextInt(l.get("teams").size()));
          Answer sold = me.send("POST", auction + "/result", bid(player, team, 5000 + random.nextInt(8) * 500));
          l = sold.status == 200 ? sold.body : me.ok("POST", auction + "/result", bid(player, null, 0));
        }
        Set<String> seen = new HashSet<>();
        Map<String, Integer> count = new HashMap<>(), spent = new HashMap<>();
        for (JsonNode r : l.get("results")) {
          assertTrue(seen.add(r.get("player").asString()));
          if (r.get("team").isNull()) continue;
          count.merge(r.get("team").asString(), 1, Integer::sum);
          spent.merge(r.get("team").asString(), r.get("price").asInt(), Integer::sum);
        }
        assertTrue(count.values().stream().allMatch(n -> n <= squad) && spent.values().stream().allMatch(n -> n <= purse));
        me.refused(409, "POST", auction + "/spin", null);
        assertEquals("Auction complete", me.ok("GET", "/api/leagues", null).get(run).get("status").asString());
        l = me.ok("POST", auction + "/again", null);
        for (JsonNode r : l.get("results")) assertTrue(!r.get("team").isNull());
      }
    }
  }
}
