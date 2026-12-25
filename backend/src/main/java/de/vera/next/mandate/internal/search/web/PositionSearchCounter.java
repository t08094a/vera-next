package de.vera.next.mandate.internal.search.web;

import de.vera.next.mandate.internal.TrustedPersons;
import de.vera.next.mandate.internal.search.PositionSearch;
import java.lang.reflect.Type;
import org.jspecify.annotations.Nullable;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

/**
 * Counts each search before its body is read, so also one whose body cannot be read (026 FR-017).
 * Beyond the limit the request ends here with 429, without a further event for the refused input.
 */
@ControllerAdvice(assignableTypes = PositionSearchController.class)
class PositionSearchCounter extends RequestBodyAdviceAdapter {

  private final PositionSearch search;
  private final TrustedPersons trustedPersons;

  /**
   * Creates the advice.
   *
   * @param search the search
   * @param trustedPersons the logged in trusted person
   */
  PositionSearchCounter(PositionSearch search, TrustedPersons trustedPersons) {
    this.search = search;
    this.trustedPersons = trustedPersons;
  }

  @Override
  public boolean supports(
      MethodParameter parameter,
      Type targetType,
      Class<? extends HttpMessageConverter<?>> converterType) {
    return true;
  }

  @Override
  public HttpInputMessage beforeBodyRead(
      HttpInputMessage input,
      MethodParameter parameter,
      Type targetType,
      Class<? extends HttpMessageConverter<?>> converterType) {
    search.count(trustedPersons.current());
    return input;
  }

  @Override
  public @Nullable Object handleEmptyBody(
      @Nullable Object body,
      HttpInputMessage input,
      MethodParameter parameter,
      Type targetType,
      Class<? extends HttpMessageConverter<?>> converterType) {
    search.count(trustedPersons.current());
    return body;
  }
}
