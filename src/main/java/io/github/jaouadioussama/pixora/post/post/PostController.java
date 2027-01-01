package io.github.jaouadioussama.pixora.post.post;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Served under {@code /api/v1/posts} at the gateway. */
@RestController
@RequestMapping("/v1/posts")
class PostController {

  private final PostService postService;

  PostController(PostService postService) {
    this.postService = postService;
  }

  @GetMapping("/{postId}")
  PostResponse read(@PathVariable String postId) {
    return postService.read(postId);
  }
}
