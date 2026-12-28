package de.vera.next.organisation.internal;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * The frequently asked questions shipped with VERA (038 FR-012, research R3). They apply until an
 * administrator changes the questions for the first time, and follow the same rules as an input.
 */
final class FaqDefaults {

  /** Class path resource with the entries. */
  private static final String RESOURCE = "/organisation/faq.json";

  /** Utility class. */
  private FaqDefaults() {}

  /**
   * Reads the shipped entries.
   *
   * @return the entries in their order
   */
  static List<FaqEntry> load() {
    try (InputStream stream = FaqDefaults.class.getResourceAsStream(RESOURCE)) {
      if (stream == null) {
        throw new IllegalStateException("Missing " + RESOURCE);
      }
      List<FaqInput.@Nullable EntryInput> entries =
          JsonMapper.shared().readValue(stream, new TypeReference<>() {});
      return FaqValidation.forChange(new FaqInput(0L, entries));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
