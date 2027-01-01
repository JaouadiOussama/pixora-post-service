package io.github.jaouadioussama.pixora.post.post;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A post. Its photos are in the order of their place. */
@Entity
class Post {

  @Id private UUID id;

  private UUID authorId;

  private Instant createdAt;

  @OneToMany
  @JoinColumn(name = "post_id")
  @OrderBy("place")
  private List<Photo> photos;

  /** Required by JPA. */
  protected Post() {}

  UUID id() {
    return id;
  }

  UUID authorId() {
    return authorId;
  }

  Instant createdAt() {
    return createdAt;
  }

  List<Photo> photos() {
    return photos;
  }
}
