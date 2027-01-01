package io.github.jaouadioussama.pixora.post.contract;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;

class ContractValidatorTest {

  private static final String GET_POST = "/api/v1/posts/01932b70-1a2b-7c3d-8e4f-5a6b7c8d9e0f";

  private static final String POST =
      """
      {
        "id": "01932b70-1a2b-7c3d-8e4f-5a6b7c8d9e0f",
        "authorId": "9b2f6f0e-3c1a-4d8b-9f2e-5a7c1d4e8b30",
        "createdAt": "2026-12-27T09:15:00Z",
        "photos": [
          {
            "url": "/media/posts/01932b6e-8f0a-7c41-a2d5-6b9e0f1a2c3d/large.jpg",
            "smallUrl": "/media/posts/01932b6e-8f0a-7c41-a2d5-6b9e0f1a2c3d/small.jpg",
            "width": 1080,
            "height": 1440
          }
        ]
      }
      """;

  private final ContractValidator contract = ContractValidator.forPostService();

  @Test
  void shouldAcceptAValidPost() {
    MockHttpServletResponse response = json(200, POST);

    assertThatCode(() -> contract.assertConforms("GET", GET_POST, response))
        .doesNotThrowAnyException();
  }

  @Test
  void shouldRejectAPostMissingARequiredField() {
    MockHttpServletResponse response = json(200, POST.replace("\"authorId\"", "\"author\""));

    assertThatThrownBy(() -> contract.assertConforms("GET", GET_POST, response))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("authorId");
  }

  @Test
  void shouldRejectAnIdThatIsNotAUuid() {
    MockHttpServletResponse response =
        json(200, POST.replace("\"9b2f6f0e-3c1a-4d8b-9f2e-5a7c1d4e8b30\"", "\"42\""));

    assertThatThrownBy(() -> contract.assertConforms("GET", GET_POST, response))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("uuid");
  }

  @Test
  void shouldRejectAStatusTheOperationDoesNotDocument() {
    MockHttpServletResponse response = json(418, "{}");

    assertThatThrownBy(() -> contract.assertConforms("GET", GET_POST, response))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("418");
  }

  private static MockHttpServletResponse json(int status, String body) {
    MockHttpServletResponse response = new MockHttpServletResponse();
    response.setStatus(status);
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    try {
      response.getWriter().write(body);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return response;
  }
}
