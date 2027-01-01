package io.github.jaouadioussama.pixora.post.post;

import io.github.jaouadioussama.pixora.post.config.ProblemException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
class PostService {

  private final PostRepository posts;

  PostService(PostRepository posts) {
    this.posts = posts;
  }

  /** Any signed-in user may read any post: all accounts are public. */
  PostResponse read(String postId) {
    return parse(postId)
        .flatMap(posts::findById)
        .map(PostService::toResponse)
        .orElseThrow(
            () ->
                new ProblemException(
                    HttpStatus.NOT_FOUND, "POST_NOT_FOUND", "This post doesn't exist."));
  }

  /** Only the full form of a UUID: {@link UUID#fromString} also takes shortened groups. */
  private static Optional<UUID> parse(String text) {
    try {
      UUID id = UUID.fromString(text);
      return id.toString().equalsIgnoreCase(text) ? Optional.of(id) : Optional.empty();
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
  }

  private static PostResponse toResponse(Post post) {
    return new PostResponse(
        post.id(),
        post.authorId(),
        post.createdAt(),
        post.photos().stream().map(PostService::toResponse).toList());
  }

  /** The URLs are relative to the app and named after the photo (ADR-0039, section 1). */
  private static PostResponse.PostPhoto toResponse(Photo photo) {
    String path = "/media/posts/" + photo.id() + "/";
    return new PostResponse.PostPhoto(
        path + "large.jpg", path + "small.jpg", photo.width(), photo.height());
  }
}
