package io.github.jaouadioussama.pixora.post.post;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.util.UUID;

/** A photo of a post. Only what reading needs is mapped: a photo in a post always has a size. */
@Entity
class Photo {

  @Id private UUID id;

  private short place;

  private int width;

  private int height;

  /** Required by JPA. */
  protected Photo() {}

  UUID id() {
    return id;
  }

  int width() {
    return width;
  }

  int height() {
    return height;
  }
}
