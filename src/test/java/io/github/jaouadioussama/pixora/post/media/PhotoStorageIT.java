package io.github.jaouadioussama.pixora.post.media;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import io.github.jaouadioussama.pixora.post.AbstractIntegrationTest;
import io.github.jaouadioussama.pixora.post.config.ProblemException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

class PhotoStorageIT extends AbstractIntegrationTest {

  private static final byte[] PHOTO = "the bytes of a photo".getBytes(UTF_8);
  private static final int TEN_MEGABYTES = 10 * 1024 * 1024;

  @Autowired private PhotoStorage storage;

  @MockitoSpyBean private S3Client s3;

  private final UUID photoId = UUID.randomUUID();
  private final String key = "posts/" + photoId;

  @Test
  void shouldStoreTheFileUnderPostsWhenTypeAndLengthAreAsSigned() throws Exception {
    URI url = storage.presignUpload(photoId, "image/jpeg", PHOTO.length);

    int status = put(url, "image/jpeg", PHOTO);

    assertThat(status).isEqualTo(200);
    assertStored("uploads", key, PHOTO);
  }

  @ParameterizedTest
  @CsvSource({"image/jpeg, -1", "image/png, 0"}) // A longer file than signed, then another type.
  void shouldRefuseTheUploadWhenTheFileIsNotAsSigned(String sentType, int signedMinusSent)
      throws Exception {
    URI url = storage.presignUpload(photoId, "image/jpeg", PHOTO.length + signedMinusSent);

    int status = put(url, sentType, PHOTO);

    assertThat(status).isEqualTo(403);
    assertNothingStored("uploads", key);
  }

  @Test
  void shouldRefuseTheReadWithoutReadingWhenNoFileWasUploaded() {
    assertRefusedWithoutReading("UPLOAD_FILE_MISSING", "No file was uploaded for this upload.");
  }

  @Test
  void shouldRefuseTheReadWithoutReadingWhenTheFileIsOverTenMegabytes() {
    upload(new byte[TEN_MEGABYTES + 1]);

    assertRefusedWithoutReading("UPLOAD_FILE_TOO_LARGE", "The file can be at most 10 MB.");
  }

  @Test
  void shouldReadTheWholeFileWhenItIsExactlyTenMegabytes() {
    byte[] file = new byte[TEN_MEGABYTES];
    new Random(1).nextBytes(file);
    upload(file);

    byte[] read = storage.readUpload(photoId);

    assertThat(read).isEqualTo(file);
  }

  @Test
  void shouldStoreBothSizesAsJpegWhenStoringTheMedia() {
    byte[] large = "the large file".getBytes(UTF_8);
    byte[] small = "the small file".getBytes(UTF_8);

    storage.storeMedia(photoId, large, small);

    assertStored("media", key + "/large.jpg", large);
    assertStored("media", key + "/small.jpg", small);
    // The stored type alone can't tell: the storage guesses it from the .jpg name.
    ArgumentCaptor<Consumer<PutObjectRequest.Builder>> puts = ArgumentCaptor.captor();
    verify(s3, times(2)).putObject(puts.capture(), any(RequestBody.class));
    assertThat(puts.getAllValues())
        .map(put -> PutObjectRequest.builder().applyMutation(put).build().contentType())
        .containsExactly("image/jpeg", "image/jpeg");
  }

  @Test
  void shouldDeleteTheUploadAndBothSizesAndSucceedWhenAskedAgain() {
    upload(PHOTO);
    storage.storeMedia(photoId, PHOTO, PHOTO);

    for (int time = 1; time <= 2; time++) { // The second time, the keys are missing.
      storage.deleteUpload(photoId);
      storage.deleteMedia(photoId);
    }

    assertNothingStored("uploads", key);
    assertNothingStored("media", key + "/large.jpg");
    assertNothingStored("media", key + "/small.jpg");
  }

  private void upload(byte[] file) {
    s3.putObject(b -> b.bucket("uploads").key(key), RequestBody.fromBytes(file));
  }

  private void assertRefusedWithoutReading(String code, String detail) {
    assertThatThrownBy(() -> storage.readUpload(photoId))
        .isInstanceOfSatisfying(
            ProblemException.class,
            problem -> {
              assertThat(problem.status()).isEqualTo(HttpStatus.BAD_REQUEST);
              assertThat(problem.code()).isEqualTo(code);
              assertThat(problem.type())
                  .hasToString(
                      "https://github.com/JaouadiOussama/pixora/blob/main/contracts/problem-types.md#"
                          + code.toLowerCase(Locale.ROOT).replace('_', '-'));
              assertThat(problem.detail()).isEqualTo(detail);
            });
    verify(s3, never()).getObject(any(GetObjectRequest.class), any(ResponseTransformer.class));
  }

  /** The uploads are stored with the signed type, the processed files as JPEG. */
  private void assertStored(String bucket, String storedKey, byte[] file) {
    ResponseBytes<GetObjectResponse> stored =
        s3.getObjectAsBytes(b -> b.bucket(bucket).key(storedKey));
    assertThat(stored.asByteArray()).isEqualTo(file);
    assertThat(stored.response().contentType()).isEqualTo("image/jpeg");
  }

  private void assertNothingStored(String bucket, String storedKey) {
    assertThatThrownBy(() -> s3.headObject(b -> b.bucket(bucket).key(storedKey)))
        .isInstanceOf(NoSuchKeyException.class);
  }

  /** What the browser does with the URL: it sets the type, and the length follows the file. */
  private static int put(URI url, String contentType, byte[] file)
      throws IOException, InterruptedException {
    try (HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()) {
      HttpRequest request =
          HttpRequest.newBuilder(url)
              .header("Content-Type", contentType)
              .PUT(BodyPublishers.ofByteArray(file))
              .build();
      return http.send(request, BodyHandlers.discarding()).statusCode();
    }
  }
}
