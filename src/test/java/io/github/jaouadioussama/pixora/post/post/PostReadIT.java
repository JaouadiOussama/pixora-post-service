package io.github.jaouadioussama.pixora.post.post;

import static io.github.jaouadioussama.pixora.post.config.TestJwtDecoderConfig.TOKENS;
import static io.github.jaouadioussama.pixora.post.post.PostRows.insertPhoto;
import static io.github.jaouadioussama.pixora.post.post.PostRows.insertPost;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import io.github.jaouadioussama.pixora.post.AbstractIntegrationTest;
import io.github.jaouadioussama.pixora.post.config.TestJwtDecoderConfig;
import io.github.jaouadioussama.pixora.post.contract.ContractValidator;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/** {@code GET /v1/posts/{postId}}, served under {@code /api} at the gateway. */
@AutoConfigureMockMvc
@Import(TestJwtDecoderConfig.class)
class PostReadIT extends AbstractIntegrationTest {

  private final ContractValidator contract = ContractValidator.forPostService();

  @Autowired private MockMvc mockMvc;
  @Autowired private JdbcTemplate jdbc;

  @Test
  void shouldGiveTheAuthorAndAnotherUserTheSamePost() throws Exception {
    UUID id = UUID.randomUUID();
    UUID author = UUID.randomUUID();
    insertPost(jdbc, id, author);
    UUID photo = insertPhoto(jdbc, "USED", id, 0, 1080, 1440);

    MockHttpServletResponse toAuthor = read(id.toString(), author);
    MockHttpServletResponse toAnother = read(id.toString(), UUID.randomUUID());

    assertAnswer(200, id.toString(), toAuthor);
    JSONAssert.assertEquals(
        """
        {"id": "%s", "authorId": "%s", "createdAt": "%s", "photos": [{
          "url": "/media/posts/%s/large.jpg", "smallUrl": "/media/posts/%s/small.jpg",
          "width": 1080, "height": 1440}]}
        """
            .formatted(id, author, PostRows.CREATED_AT, photo, photo),
        toAuthor.getContentAsString(),
        JSONCompareMode.STRICT);
    assertThat(toAnother.getContentAsString()).isEqualTo(toAuthor.getContentAsString());
  }

  @Test
  void shouldListThePhotosInTheirPlaceOrder() throws Exception {
    UUID id = UUID.randomUUID();
    insertPost(jdbc, id, UUID.randomUUID());
    UUID third = insertPhoto(jdbc, "USED", id, 2, 3, 3);
    UUID first = insertPhoto(jdbc, "USED", id, 0, 1, 1);
    UUID second = insertPhoto(jdbc, "USED", id, 1, 2, 2);

    MockHttpServletResponse response = read(id.toString(), UUID.randomUUID());

    assertAnswer(200, id.toString(), response);
    assertThat(response.getContentAsString())
        .containsSubsequence(first.toString(), second.toString(), third.toString());
  }

  @Test
  void shouldReadAPostByItsIdInCapitals() throws Exception {
    UUID id = UUID.fromString("01932b70-1a2b-7c3d-8e4f-00000000000a");
    insertPost(jdbc, id, UUID.randomUUID());
    insertPhoto(jdbc, "USED", id, 0, 1, 1);

    MockHttpServletResponse response = read(id.toString().toUpperCase(), UUID.randomUUID());

    assertThat(response.getStatus()).isEqualTo(200);
  }

  @Test
  void shouldAnswerPostNotFoundForAnUnknownId() throws Exception {
    String id = UUID.randomUUID().toString();

    assertPostNotFound(id, read(id, UUID.randomUUID()));
  }

  @ParameterizedTest
  @ValueSource(strings = {"42", "uploads", "1932b70-1a2b-7c3d-8e4f-00000000000b"})
  void shouldAnswerPostNotFoundWhenTheIdIsNotAUuid(String notAUuid) throws Exception {
    // The last one lacks a leading zero: Java would read it as this post's id.
    UUID id = UUID.fromString("01932b70-1a2b-7c3d-8e4f-00000000000b");
    jdbc.update("DELETE FROM photo WHERE post_id = ?", id);
    jdbc.update("DELETE FROM post WHERE id = ?", id);
    insertPost(jdbc, id, UUID.randomUUID());
    insertPhoto(jdbc, "USED", id, 0, 1, 1);

    assertPostNotFound(notAUuid, read(notAUuid, UUID.randomUUID()));
  }

  @Test
  void shouldAnswerUnauthenticatedWithoutAToken() throws Exception {
    UUID id = UUID.randomUUID();
    insertPost(jdbc, id, UUID.randomUUID());
    insertPhoto(jdbc, "USED", id, 0, 1, 1);

    MockHttpServletResponse response =
        mockMvc.perform(get("/v1/posts/{postId}", id)).andReturn().getResponse();

    assertAnswer(401, id.toString(), response);
    assertThat(response.getContentAsString()).doesNotContain("authorId");
  }

  private MockHttpServletResponse read(String postId, UUID user) throws Exception {
    return mockMvc
        .perform(
            get("/v1/posts/{postId}", postId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKENS.validFor(user)))
        .andReturn()
        .getResponse();
  }

  private void assertAnswer(int status, String postId, MockHttpServletResponse response) {
    assertThat(response.getStatus()).isEqualTo(status);
    contract.assertConforms("GET", "/api/v1/posts/" + postId, response);
  }

  private void assertPostNotFound(String postId, MockHttpServletResponse response)
      throws Exception {
    assertAnswer(404, postId, response);
    assertThat(response.getContentAsString())
        .contains("\"code\":\"POST_NOT_FOUND\"", "This post doesn't exist.");
  }
}
