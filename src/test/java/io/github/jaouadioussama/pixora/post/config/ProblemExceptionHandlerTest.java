package io.github.jaouadioussama.pixora.post.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@ExtendWith(OutputCaptureExtension.class)
@WebMvcTest(ProblemExceptionHandlerTest.FailingController.class)
// The security filter chain has its own tests (SecurityConfigTest).
@AutoConfigureMockMvc(addFilters = false)
@Import({ProblemExceptionHandler.class, ProblemExceptionHandlerTest.FailingController.class})
class ProblemExceptionHandlerTest {

  private static final int JSON_BODY_LIMIT = 32_768;

  @Autowired private MockMvc mockMvc;

  @Test
  void shouldReturn500ProblemWithoutLeakingDetailsOnUnexpectedException(CapturedOutput log)
      throws Exception {
    mockMvc
        .perform(get("/v1/boom"))
        .andExpect(status().isInternalServerError())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(500))
        .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
        .andExpect(jsonPath("$.instance").value("/v1/boom"))
        .andExpect(jsonPath("$.detail").value("An unexpected error occurred."))
        .andExpect(jsonPath("$.traceId").doesNotExist())
        .andExpect(content().string(not(containsString("SELECT"))))
        .andExpect(content().string(not(containsString("FailingController"))));

    assertThat(log).contains("SELECT * FROM post failed in FailingController");
  }

  @Test
  void shouldReturn404ProblemWhenTheResourceDoesNotExist() throws Exception {
    mockMvc
        .perform(get("/v1/missing"))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.code").value("NOT_FOUND"))
        .andExpect(jsonPath("$.traceId").doesNotExist());
  }

  @Test
  void shouldReturn405ProblemWhenTheMethodIsNotAllowed() throws Exception {
    mockMvc
        .perform(post("/v1/boom"))
        .andExpect(status().isMethodNotAllowed())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
  }

  @Test
  void shouldReturnInternalErrorProblemWhenSpringRaisesA500(CapturedOutput log) throws Exception {
    mockMvc
        .perform(get("/v1/unmapped"))
        .andExpect(status().isInternalServerError())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
        .andExpect(jsonPath("$.detail").value("An unexpected error occurred."))
        .andExpect(content().string(not(containsString("path variable"))));

    assertThat(log).contains("MissingPathVariableException");
  }

  @Test
  void shouldReturn401ProblemWhenAuthenticationFails() throws Exception {
    mockMvc
        .perform(get("/v1/unauthenticated"))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  @Test
  void shouldReturn403ProblemWhenAccessIsDenied() throws Exception {
    mockMvc
        .perform(get("/v1/forbidden"))
        .andExpect(status().isForbidden())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(403))
        .andExpect(jsonPath("$.code").value("FORBIDDEN"))
        .andExpect(jsonPath("$.traceId").doesNotExist());
  }

  @Test
  void shouldReturnTheProblemOfAProblemException() throws Exception {
    mockMvc
        .perform(get("/v1/gone"))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.code").value("THING_NOT_FOUND"))
        .andExpect(jsonPath("$.detail").value("No thing has this name."))
        .andExpect(jsonPath("$.instance").value("/v1/gone"));
  }

  @Test
  void shouldSendTheTypeAndTitleOfAProblemThatHasThem() throws Exception {
    mockMvc
        .perform(get("/v1/clash"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.type").value("https://example.test/problems#clash"))
        .andExpect(jsonPath("$.title").value("Things clash"))
        .andExpect(jsonPath("$.code").value("THING_CLASH"));
  }

  @Test
  void shouldReturnTheBusyProblemWithRetryAfter() throws Exception {
    mockMvc
        .perform(get("/v1/busy"))
        .andExpect(status().isServiceUnavailable())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(header().string(HttpHeaders.RETRY_AFTER, "2"))
        .andExpect(jsonPath("$.status").value(503))
        .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"))
        .andExpect(jsonPath("$.detail").value("Another photo is being processed, retry shortly."))
        .andExpect(jsonPath("$.instance").value("/v1/busy"));
  }

  @Test
  void shouldReturnValidationFailedWithTheFieldErrors() throws Exception {
    mockMvc
        .perform(get("/v1/invalid"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(
            jsonPath("$.type")
                .value(
                    "https://github.com/JaouadiOussama/pixora/blob/main/contracts/problem-types.md#validation-failed"))
        .andExpect(jsonPath("$.title").value("Validation failed"))
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.errors.length()").value(1))
        .andExpect(jsonPath("$.errors[0].field").value("size"))
        .andExpect(jsonPath("$.errors[0].code").value("TOO_LARGE"))
        .andExpect(jsonPath("$.errors[0].message").value("Too large."));
  }

  @Test
  void shouldReturnTheRateLimitProblemWithRetryAfter() throws Exception {
    mockMvc
        .perform(get("/v1/limited"))
        .andExpect(status().isTooManyRequests())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(header().string(HttpHeaders.RETRY_AFTER, "90"))
        .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
        .andExpect(jsonPath("$.detail").value("Too many uploads."));
  }

  @Test
  void shouldAskForAtLeastOneSecondWhenTheWaitIsAlreadyOver() {
    var refusal = new RateLimitedException("Too many uploads.", Duration.ZERO);

    assertThat(refusal.retryAfterSeconds()).isEqualTo(1);
  }

  @Test
  void shouldAcceptAJsonBodyAtTheLimit() throws Exception {
    mockMvc.perform(jsonBodyOf(JSON_BODY_LIMIT)).andExpect(status().isOk());
  }

  // Through the gateway such a body gets its 413; a service called without it answers 400.
  @Test
  void shouldReturn400WhenTheBodyIsOverTheLimit() throws Exception {
    mockMvc
        .perform(jsonBodyOf(JSON_BODY_LIMIT + 1))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
        .andExpect(jsonPath("$.errors").doesNotExist());
  }

  private static MockHttpServletRequestBuilder jsonBodyOf(int bytes) {
    String empty = "{\"text\":\"\"}";
    String body = "{\"text\":\"" + "x".repeat(bytes - empty.length()) + "\"}";
    return post("/v1/echo").contentType(MediaType.APPLICATION_JSON).content(body);
  }

  @RestController
  static class FailingController {

    @PostMapping("/v1/echo")
    void echo(@RequestBody Map<String, String> body) {}

    @GetMapping("/v1/limited")
    String limited() {
      throw new RateLimitedException("Too many uploads.", Duration.ofSeconds(90));
    }

    @GetMapping("/v1/invalid")
    String invalid() {
      throw new ValidationFailedException(
          List.of(new ValidationFailedException.FieldError("size", "TOO_LARGE", "Too large.")));
    }

    @GetMapping("/v1/clash")
    String clash() {
      throw new ProblemException(
          HttpStatus.CONFLICT,
          "THING_CLASH",
          "These two things clash.",
          URI.create("https://example.test/problems#clash"),
          "Things clash");
    }

    @GetMapping("/v1/gone")
    String gone() {
      throw new ProblemException(
          HttpStatus.NOT_FOUND, "THING_NOT_FOUND", "No thing has this name.");
    }

    @GetMapping("/v1/busy")
    String busy() {
      throw new RetryLaterException(
          HttpStatus.SERVICE_UNAVAILABLE,
          "SERVICE_UNAVAILABLE",
          "Another photo is being processed, retry shortly.",
          Duration.ofMillis(1500));
    }

    @GetMapping("/v1/unauthenticated")
    String unauthenticated() {
      throw new BadCredentialsException("bad");
    }

    @GetMapping("/v1/forbidden")
    String forbidden() {
      throw new AccessDeniedException("no");
    }

    // The mapping has no {id}, so Spring itself fails the request with a 500.
    @GetMapping("/v1/unmapped")
    String unmapped(@PathVariable String id) {
      return id;
    }

    @GetMapping("/v1/boom")
    String boom() {
      throw new IllegalStateException("SELECT * FROM post failed in FailingController");
    }
  }
}
