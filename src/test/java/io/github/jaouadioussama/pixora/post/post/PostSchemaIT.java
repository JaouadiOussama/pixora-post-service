package io.github.jaouadioussama.pixora.post.post;

import static io.github.jaouadioussama.pixora.post.post.PostRows.insertPhoto;
import static io.github.jaouadioussama.pixora.post.post.PostRows.insertPost;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.jaouadioussama.pixora.post.AbstractIntegrationTest;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

class PostSchemaIT extends AbstractIntegrationTest {

  @Autowired private JdbcTemplate jdbc;

  @Test
  void shouldRefuseTwoPhotosInTheSamePlace() {
    UUID post = post();
    insertPhoto(jdbc, "USED", post, 9, 1, 1);

    assertRefused("photo_post_id_place_key", "USED", post, 9, 1, 1);
  }

  @ParameterizedTest
  @CsvSource({"USED, false, 0", "USED, true, ", "READY, true, ", "READY, false, 0"})
  void shouldRefuseAPostOrPlaceThatDoesNotMatchTheUsedStatus(
      String status, boolean inAPost, @Nullable Integer place) {
    UUID post = inAPost ? post() : null;

    assertRefused("photo_used_check", status, post, place, 1, 1);
  }

  @ParameterizedTest
  @ValueSource(ints = {-1, 10})
  void shouldRefuseAPlaceOutsideZeroToNine(int place) {
    assertRefused("photo_place_check", "USED", post(), place, 1, 1);
  }

  @Test
  void shouldRefuseAPhotoOfAPostThatDoesNotExist() {
    assertRefused("photo_post_id_fkey", "USED", UUID.randomUUID(), 0, 1, 1);
  }

  @Test
  void shouldRefuseAnUnknownStatus() {
    assertRefused("photo_status_check", "SHARED", null, null, null, null);
  }

  @Test
  void shouldAcceptEveryStatusOfAPhotoOutsideAPost() {
    assertThatCode(
            () -> {
              insertPhoto(jdbc, "PENDING", null, null, null, null);
              insertPhoto(jdbc, "PROCESSING", null, null, null, null);
              insertPhoto(jdbc, "READY", null, null, 1, 1);
              insertPhoto(jdbc, "RETIRED", null, null, null, null);
            })
        .doesNotThrowAnyException();
  }

  @ParameterizedTest
  @CsvSource({
    "photo_size_check, READY, , 1",
    "photo_size_check, READY, 1, ",
    "photo_width_check, READY, 0, 1",
    "photo_height_check, READY, 1, 0"
  })
  void shouldRefuseAReadyPhotoWithoutItsSize(
      String constraint, String status, @Nullable Integer width, @Nullable Integer height) {
    assertRefused(constraint, status, null, null, width, height);
  }

  @Test
  void shouldRefuseAUsedPhotoWithoutItsSize() {
    assertRefused("photo_size_check", "USED", post(), 0, null, null);
  }

  private UUID post() {
    UUID id = UUID.randomUUID();
    insertPost(jdbc, id, UUID.randomUUID());
    return id;
  }

  private void assertRefused(
      String constraint,
      String status,
      @Nullable UUID post,
      @Nullable Integer place,
      @Nullable Integer width,
      @Nullable Integer height) {
    assertThatThrownBy(() -> insertPhoto(jdbc, status, post, place, width, height))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining(constraint);
  }
}
