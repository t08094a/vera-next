package de.vera.next.reference.internal.web;

import de.vera.next.reference.internal.ReferenceStore;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The current reference values for the form of harvest values (014 FR-014, FR-020). Only for
 * trusted persons; the filter chain of {@code identity} demands the role for all of {@code
 * /api/**}. Only the current state, no history.
 */
@RestController
@ConditionalOnWebApplication
class ReferenceController {

  private final ReferenceStore store;

  /**
   * Creates the controller.
   *
   * @param store the stored values
   */
  ReferenceController(ReferenceStore store) {
    this.store = store;
  }

  /**
   * Returns the current values.
   *
   * @return yields and the newest price issue
   */
  @GetMapping(path = "/api/reference-values", produces = MediaType.APPLICATION_JSON_VALUE)
  Map<String, @Nullable Object> current() {
    return ReferenceViews.current(store);
  }
}
