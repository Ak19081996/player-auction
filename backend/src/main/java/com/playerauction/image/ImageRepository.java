package com.playerauction.image;

import com.playerauction.common.Problem;
import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Photos and logos live in the database, because files on Render's free servers do not last. */
@Repository
public class ImageRepository {

  record Image(String type, byte[] data) {}

  private static final int MAX_PER_ACCOUNT = 3000;

  private final JdbcClient db;

  ImageRepository(JdbcClient db) {
    this.db = db;
  }

  UUID add(UUID userId, String type, byte[] data) {
    int count = db.sql("select count(*) from images where user_id = ?").param(userId).query(Integer.class).single();
    if (count >= MAX_PER_ACCOUNT) throw Problem.badRequest("This account has reached its limit for photos.");
    return db.sql("insert into images (user_id, type, data) values (?, ?, ?) returning id")
        .params(userId, type, data).query(UUID.class).single();
  }

  Optional<Image> find(UUID id, UUID userId) {
    return db.sql("select type, data from images where id = ? and user_id = ?").params(id, userId)
        .query((row, n) -> new Image(row.getString("type"), row.getBytes("data"))).optional();
  }

  /** Swaps the picture on a player or league: checks the new one belongs to this account, and removes the old one. */
  public void replace(UUID userId, UUID before, UUID after) {
    if (Objects.equals(before, after)) return;
    if (after != null && db.sql("select 1 from images where id = ? and user_id = ?").params(after, userId)
        .query(Integer.class).optional().isEmpty()) {
      throw Problem.badRequest("Upload the picture again.");
    }
    if (before != null) db.sql("delete from images where id = ?").param(before).update();
  }

  public void delete(Collection<UUID> ids) {
    if (!ids.isEmpty()) db.sql("delete from images where id in (:ids)").param("ids", ids).update();
  }

  /** Removes uploads that were never saved to a player or league. */
  @EventListener(ApplicationReadyEvent.class)
  public void deleteUnused() {
    db.sql("""
        delete from images i where created_at < now() - interval '1 day'
          and not exists (select 1 from players where photo_id = i.id)
          and not exists (select 1 from leagues where logo_id = i.id)""").update();
  }
}
