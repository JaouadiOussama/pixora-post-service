package io.github.jaouadioussama.pixora.post.post;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

interface PostRepository extends Repository<Post, UUID> {

  /** One query, so the post and its photos are read at the same moment. */
  @EntityGraph(attributePaths = "photos")
  Optional<Post> findById(UUID id);
}
