package io.github.jaouadioussama.pixora.post.media;

import io.github.jaouadioussama.pixora.post.config.ProblemException;
import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/** The photo files in object storage, under post-service's {@code posts/} prefix (ADR-0039). */
@Component
class PhotoStorage {

  /** The largest photo a user can upload. */
  static final int MAX_UPLOAD_BYTES = 10 * 1024 * 1024;

  private static final Duration UPLOAD_URL_LIFETIME = Duration.ofMinutes(5);

  private static final String CATALOG =
      "https://github.com/JaouadiOussama/pixora/blob/main/contracts/problem-types.md#";

  private final S3Client s3;
  private final S3Presigner presigner;
  private final String uploadsBucket;
  private final String mediaBucket;

  PhotoStorage(S3Client s3, S3Presigner presigner, PhotoStorageProperties storage) {
    this.s3 = s3;
    this.presigner = presigner;
    this.uploadsBucket = storage.uploadsBucket();
    this.mediaBucket = storage.mediaBucket();
  }

  /**
   * A URL that lets its holder {@code PUT} one file of exactly this type and length. Keep it out of
   * logs.
   */
  URI presignUpload(UUID photoId, String contentType, long contentLength) {
    return URI.create(
        presigner
            .presignPutObject(
                request ->
                    request
                        .signatureDuration(UPLOAD_URL_LIFETIME)
                        .putObjectRequest(
                            put ->
                                put.bucket(uploadsBucket)
                                    .key(key(photoId))
                                    .contentType(contentType)
                                    .contentLength(contentLength)))
            .url()
            .toExternalForm());
  }

  /**
   * The file the browser uploaded. The presigned URL can still replace it, so its size is checked
   * again on the answer to the read.
   *
   * @throws ProblemException {@code UPLOAD_FILE_MISSING} or {@code UPLOAD_FILE_TOO_LARGE}
   */
  byte[] readUpload(UUID photoId) {
    try {
      long size =
          s3.headObject(request -> request.bucket(uploadsBucket).key(key(photoId))).contentLength();
      if (size > MAX_UPLOAD_BYTES) {
        throw fileTooLarge();
      }
      // Read inside the call: the client's time limits stop counting once getObject returns.
      byte[] file =
          s3.getObject(
              request -> request.bucket(uploadsBucket).key(key(photoId)),
              (response, body) -> {
                if (response.contentLength() > MAX_UPLOAD_BYTES) {
                  body.abort(); // Closing alone would read the rest of the file.
                  return null;
                }
                return body.readNBytes(MAX_UPLOAD_BYTES);
              });
      if (file == null) {
        throw fileTooLarge(); // Not inside the call: the SDK would wrap it.
      }
      return file;
    } catch (NoSuchKeyException e) {
      throw refusal(
          "UPLOAD_FILE_MISSING", "No file uploaded", "No file was uploaded for this upload.");
    }
  }

  /** Stores the two sizes made from it, both JPEG. */
  void storeMedia(UUID photoId, byte[] large, byte[] small) {
    put(largeKey(photoId), large);
    put(smallKey(photoId), small);
  }

  /** Deletes the file the browser uploaded. Succeeds if there is none. */
  void deleteUpload(UUID photoId) {
    delete(uploadsBucket, key(photoId));
  }

  /** Deletes the two sizes made from it. Succeeds if there are none. */
  void deleteMedia(UUID photoId) {
    delete(mediaBucket, largeKey(photoId));
    delete(mediaBucket, smallKey(photoId));
  }

  private void put(String key, byte[] jpeg) {
    s3.putObject(
        request -> request.bucket(mediaBucket).key(key).contentType("image/jpeg"),
        RequestBody.fromBytes(jpeg));
  }

  private void delete(String bucket, String key) {
    s3.deleteObject(request -> request.bucket(bucket).key(key));
  }

  private static ProblemException fileTooLarge() {
    return refusal("UPLOAD_FILE_TOO_LARGE", "File too large", "The file can be at most 10 MB.");
  }

  /** A problem with its own entry in the hub's problem catalog, anchored after its code. */
  private static ProblemException refusal(String code, String title, String detail) {
    URI type = URI.create(CATALOG + code.toLowerCase(Locale.ROOT).replace('_', '-'));
    return new ProblemException(HttpStatus.BAD_REQUEST, code, detail, type, title);
  }

  private static String key(UUID photoId) {
    return "posts/" + photoId;
  }

  private static String largeKey(UUID photoId) {
    return key(photoId) + "/large.jpg";
  }

  private static String smallKey(UUID photoId) {
    return key(photoId) + "/small.jpg";
  }
}
