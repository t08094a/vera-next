package de.vera.next.organisation.internal;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Input of a change of the frequently asked questions (038 contracts/api.md: FaqChange).
 *
 * @param version the version read before
 * @param entries all entries in the new order
 */
public record FaqInput(@Nullable Long version, @Nullable List<@Nullable EntryInput> entries) {

  /**
   * Input of one entry.
   *
   * @param topic the topic
   * @param question the question
   * @param answer the answer
   */
  public record EntryInput(
      @Nullable String topic, @Nullable String question, @Nullable String answer) {}
}
