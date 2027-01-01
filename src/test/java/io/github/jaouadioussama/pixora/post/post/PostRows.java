package io.github.jaouadioussama.pixora.post.post;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.JdbcTemplate;

/** Inserts the rows that creating a post will write (ADR-0039). */
final class PostRows {

  static final String CREATED_AT = "2026-12-27T09:15:00Z";

  private PostRows() {}

  static void insertPost(JdbcTemplate jdbc, UUID id, UUID authorId) {
    jdbc.update(
        "INSERT INTO post (id, author_id, created_at) VALUES (?, ?, ?)",
        id,
        authorId,
        OffsetDateTime.parse(CREATED_AT));
  }

  static UUID insertPhoto(
      JdbcTemplate jdbc,
      String status,
      @Nullable UUID postId,
      @Nullable Integer place,
      @Nullable Integer width,
      @Nullable Integer height) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO photo (id, owner_id, status, created_at, post_id, place, width, height)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
        id,
        UUID.randomUUID(),
        status,
        OffsetDateTime.parse(CREATED_AT),
        postId,
        place,
        width,
        height);
    return id;
  }
}
