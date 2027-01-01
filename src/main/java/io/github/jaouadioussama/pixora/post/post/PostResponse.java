package io.github.jaouadioussama.pixora.post.post;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The {@code Post} schema of the OpenAPI contract: the author is an id and nothing else. */
record PostResponse(UUID id, UUID authorId, Instant createdAt, List<PostPhoto> photos) {

  record PostPhoto(String url, String smallUrl, int width, int height) {}
}
